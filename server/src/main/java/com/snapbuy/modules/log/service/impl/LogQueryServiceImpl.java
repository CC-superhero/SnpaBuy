package com.snapbuy.modules.log.service.impl;

import com.snapbuy.core.persistence.AuditedEntity;
import com.snapbuy.core.persistence.EntityRepository;
import com.snapbuy.modules.auth.mapper.LoginLogRepository;
import com.snapbuy.modules.log.entity.ErrorLog;
import com.snapbuy.modules.log.mapper.ApiLogRepository;
import com.snapbuy.modules.log.mapper.BusinessLogRepository;
import com.snapbuy.modules.log.mapper.ErrorLogRepository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.BusinessException;
import com.snapbuy.core.secure.utils.SecureUtil;
import com.snapbuy.modules.log.service.LogQueryService;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class LogQueryServiceImpl implements LogQueryService {
    private final Map<String, EntityRepository<? extends AuditedEntity>> tables;
    public LogQueryServiceImpl(ApiLogRepository api, LoginLogRepository login,
                               BusinessLogRepository business, ErrorLogRepository error) {
        tables = Map.of("api", api, "business", business, "error", error, "login", login);
    }

    @Override
    public Result page(String type, Query query) {
        return read(tables.get(type), type, query);
    }

    private <T extends AuditedEntity> Result read(EntityRepository<T> table, String type, Query q) {
        if (q.start() != null && q.end() != null && !q.end().isAfter(q.start()))
            throw new BusinessException("结束时间须晚于开始时间");
        var zone = storageZone(type);
        var filter = Wrappers.<T>query()
                .eq(q.traceId() != null && !q.traceId().isBlank(), "trace_id", q.traceId())
                .eq(q.actorId() != null, type.equals("login") ? "user_id" : "actor_id", q.actorId())
                .orderByDesc("created_at", "id");
        if (q.start() != null) filter.ge("created_at", q.start().atZone(zone).toLocalDateTime());
        if (q.end() != null) filter.lt("created_at", q.end().atZone(zone).toLocalDateTime());
        switch (type) {
            case "login" -> filter.eq(q.accountMask() != null, "account_mask", q.accountMask())
                    .eq(q.result() != null, "result", q.result());
            case "api" -> filter.eq(q.route() != null, "route", q.route())
                    .eq(q.httpStatus() != null, "http_status", q.httpStatus())
                    .ge(q.minCostMs() != null, "cost_ms", q.minCostMs());
            case "business" -> filter.eq(q.module() != null, "module", q.module())
                    .eq(q.action() != null, "action", q.action())
                    .eq(q.targetNo() != null, "target_no", q.targetNo());
            case "error" -> filter.eq(q.errorType() != null, "error_type", q.errorType())
                    .like(q.location() != null, "location", q.location());
        }
        if (type.equals("error")) filter.select("id","created_at","actor_id","trace_id","source","error_type","error_code","location","safe_summary");
        var page = table.selectPage(new Page<>(q.page(), q.size()), filter);
        return new Result(page.getRecords().stream().map(row -> entry(row, zone)).toList(), page.getTotal());
    }

    // 登录审计按业务本地时间写入，三类诊断日志按 UTC 写入。查询边界和返回值必须使用同一时区。
    private static ZoneId storageZone(String type) {
        return "login".equals(type) ? ZoneId.systemDefault() : ZoneOffset.UTC;
    }

    private static Entry entry(AuditedEntity row, ZoneId zone) {
        return new Entry(row, row.getCreatedAt().atZone(zone).toInstant(),
                row.getUpdatedAt() == null ? null : row.getUpdatedAt().atZone(zone).toInstant());
    }

    @Override
    public Entry detail(String type, String id) {
        var row = tables.get(type).findById(id).orElseThrow(() -> new BusinessException("日志不存在"));
        if (row instanceof ErrorLog error && !SecureUtil.permitted("log-error:stack")) error.stackExcerpt = null;
        return entry(row, storageZone(type));
    }
}
