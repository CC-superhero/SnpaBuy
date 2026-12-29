package com.snapbuy.core.logging;

import com.snapbuy.core.persistence.EntityRepository;
import com.snapbuy.modules.log.entity.ApiLog;
import com.snapbuy.modules.log.entity.BusinessLog;
import com.snapbuy.modules.log.entity.DiagnosticEvent;
import com.snapbuy.modules.log.entity.ErrorLog;
import com.snapbuy.modules.log.mapper.ApiLogRepository;
import com.snapbuy.modules.log.mapper.BusinessLogRepository;
import com.snapbuy.modules.log.mapper.ErrorLogRepository;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;

@Component
public class DiagnosticWriter {
    private static final Logger LOG = LoggerFactory.getLogger(DiagnosticWriter.class);
    private final BlockingQueue<DiagnosticEvent> queue = new ArrayBlockingQueue<>(8192);
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    private final ApiLogRepository api;
    private final BusinessLogRepository business;
    private final ErrorLogRepository errors;
    private final ObjectMapper json;
    private final Path spool;
    private final String environment;
    private final int batch;
    private final int apiDays, businessDays, errorDays;

    public DiagnosticWriter(ApiLogRepository api, BusinessLogRepository business, ErrorLogRepository errors,
                            @Value("${snapbuy.diagnostics.api-days}") int apiDays,
                            @Value("${snapbuy.diagnostics.business-days}") int businessDays,
                            @Value("${snapbuy.diagnostics.error-days}") int errorDays,
                            ObjectMapper json, @Value("${snapbuy.environment}") String environment,
                            @Value("${snapbuy.diagnostics.directory}") String directory,
                            @Value("${snapbuy.diagnostics.batch}") int batch) {
        if (apiDays < 1 || businessDays < 1 || errorDays < 1) throw new IllegalArgumentException("日志保留天数无效");
        this.apiDays = apiDays;
        this.businessDays = businessDays;
        this.errorDays = errorDays;
        this.api = api;
        this.business = business;
        this.errors = errors;
        this.json = json;
        this.environment = environment;
        this.batch = batch;
        if (batch < 1 || batch > 1000) throw new IllegalArgumentException("日志批量范围为 1–1000");
        spool = Path.of(directory, environment);
        executor.scheduleWithFixedDelay(this::flush, 500, 200, TimeUnit.MILLISECONDS);
        executor.scheduleWithFixedDelay(this::recover, 10, 10, TimeUnit.SECONDS);
    }

    public void record(DiagnosticEvent event, String actor) {
        try {
            event.eventId = event.id = IdWorker.getIdStr();
            event.traceId = MDC.get("traceId");
            event.actorId = actor;
            event.environment = environment;
            event.onInsert(actor, LocalDateTime.now(ZoneOffset.UTC));
            if (event instanceof ApiLog a && a.recordReason == 4 && queue.remainingCapacity() < 1024) return;
            if (!queue.offer(event)) persist(event);
        } catch (Exception ex) {
            LOG.error("日志应急写入失败 event={} type={}", event.id, ex.getClass().getSimpleName());
        }
    }

    public void transition(int type, String id, String actor, Integer before, int after) {
        var event = new BusinessLog();
        event.module = event.targetType = type;
        event.targetNo = id;
        event.action = after;
        event.fromState = before;
        event.toState = after;
        afterCommit(event, actor);
    }

    public void business(int module, int action, String target, String actor) {
        var event = new BusinessLog();
        event.module = event.targetType = module;
        event.targetNo = target;
        event.action = action;
        afterCommit(event, actor);
    }

    private void afterCommit(BusinessLog event, String actor) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { record(event, actor); }
        });
    }

    private void persist(DiagnosticEvent event) throws IOException {
        Files.createDirectories(spool);
        var file = spool.resolve(event.id + ".tmp");
        json.writeValue(file.toFile(), event);
        Files.move(file, spool.resolve(event.getClass().getSimpleName() + "-" + event.id + ".json"));
    }

    private void flush() {
        List<DiagnosticEvent> rows = new ArrayList<>();
        queue.drainTo(rows, batch);
        if (rows.isEmpty()) return;
        write(api, rows, ApiLog.class);
        write(business, rows, BusinessLog.class);
        write(errors, rows, ErrorLog.class);
    }

    private <T extends DiagnosticEvent> void write(EntityRepository<T> table, List<DiagnosticEvent> rows, Class<T> type) {
        var items = rows.stream().filter(type::isInstance).map(type::cast).toList();
        if (items.isEmpty()) return;
        try {
            table.insert(items);
        } catch (Exception failure) {
            LOG.warn("日志批写失败，转入补写 type={} count={}", type.getSimpleName(), items.size());
            for (var event : items) try {
                persist(event);
            } catch (IOException e) {
                LOG.error("日志补写文件不可写 event={}", event.id);
            }
        }
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void cleanup() {
        cleanup(api, apiDays);
        cleanup(business, businessDays);
        cleanup(errors, errorDays);
    }

    private <T extends DiagnosticEvent> void cleanup(EntityRepository<T> table, int days) {
        var now = LocalDateTime.now(ZoneOffset.UTC);
        var rows = table.selectList(com.baomidou.mybatisplus.core.toolkit.Wrappers.<T>query()
                .select("id").lt("created_at", now.minusDays(days)).orderByAsc("created_at", "id").last("limit " + batch));
        if (!rows.isEmpty()) table.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<T>update()
                .in("id", rows.stream().map(e -> e.id).toList()).set("is_delete", 1)
                .set("updated_at", now).set("updated_by", null));
    }

    private void recover() {
        if (!Files.isDirectory(spool)) return;
        try (var files = Files.list(spool)) {
            for (var path : files.filter(p -> p.toString().endsWith(".json")).limit(batch).toList()) {
                switch (path.getFileName().toString().split("-")[0]) {
                    case "ApiLog" -> restore(api, path, ApiLog.class);
                    case "BusinessLog" -> restore(business, path, BusinessLog.class);
                    case "ErrorLog" -> restore(errors, path, ErrorLog.class);
                }
            }
        } catch (Exception e) {
            LOG.warn("诊断日志待补写 type={}", e.getClass().getSimpleName());
        }
    }

    private <T extends DiagnosticEvent> void restore(EntityRepository<T> repo, Path path, Class<T> type) throws IOException {
        var item = json.readValue(path.toFile(), type);
        item.onInsert(item.actorId, item.createdAt);
        if (repo.selectById(item.id) == null) repo.insert(item);
        Files.deleteIfExists(path);
    }

    @PreDestroy
    public void close() throws InterruptedException {
        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);
        while (!queue.isEmpty()) flush();
    }
}
