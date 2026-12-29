package com.snapbuy.modules.operation.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.operation.entity.BusinessConfig;
import com.snapbuy.modules.operation.mapper.BusinessConfigRepository;
import com.snapbuy.modules.operation.service.ConfigService;
import com.snapbuy.modules.operation.service.OperationLogService;
import com.snapbuy.core.Codes.AuditAction;
import com.snapbuy.modules.auth.service.CurrentUserService;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConfigServiceImpl implements ConfigService {
    private final BusinessConfigRepository configs;
    private final CurrentUserService currentUser;
    private final OperationLogService audit;
    public ConfigServiceImpl(BusinessConfigRepository configs, CurrentUserService currentUser, OperationLogService audit) {
        this.audit = audit;
        this.configs = configs; this.currentUser = currentUser;
    }

    @Override
    public Views.SettingsView userSettings() {
        currentUser.current();
        return settings();
    }

    @Override
    public Views.SettingsView adminSettings() {
        currentUser.requireAdmin();
        return settings();
    }

    @Override
    public Views.SettingsView settings() {
        var values = new java.util.HashMap<String,BigDecimal>();
        for (var row : configs.selectList(null))
            values.put(row.getConfigKey(), new BigDecimal(row.getConfigValue()));
        return new Views.SettingsView(values.getOrDefault("purchasePointsPerYuan", BigDecimal.TEN),
                values.getOrDefault("invitePointsPerYuan", new BigDecimal("0.01")),
                values.getOrDefault("couponAmount", BigDecimal.valueOf(50)));
    }

    @Override
    @Transactional
    public Views.SettingsView update(Requests.BusinessSettings input) {
        var actor = currentUser.requireAdmin();
        if (input.purchasePointsPerYuan() == null || input.purchasePointsPerYuan().signum() <= 0
                || input.invitePointsPerYuan() == null || input.invitePointsPerYuan().signum() < 0
                || input.couponAmount() == null || input.couponAmount().signum() <= 0) {
            throw new BusinessException("业务比例和优惠券面额需为有效正数");
        }
        configs.selectList(com.baomidou.mybatisplus.core.toolkit.Wrappers.<BusinessConfig>query().orderByAsc("config_key").last("for update"));
        var before = settings();
        set("purchasePointsPerYuan", input.purchasePointsPerYuan());
        set("invitePointsPerYuan", input.invitePointsPerYuan());
        set("couponAmount", input.couponAmount());
        var after = settings();
        audit.log(actor, null, AuditAction.SETTINGS, "抢购积分 " + before.purchasePointsPerYuan() + " → " + after.purchasePointsPerYuan()
                + "，邀请积分 " + before.invitePointsPerYuan() + " → " + after.invitePointsPerYuan()
                + "，优惠券面额 " + before.couponAmount() + " → " + after.couponAmount());
        return after;
    }

    @Override
    public BigDecimal value(String key, String fallback) {
        return configs.findById(key).map(c -> new BigDecimal(c.getConfigValue())).orElse(new BigDecimal(fallback));
    }

    private void set(String key, BigDecimal val) {
        configs.insertOrUpdate(new BusinessConfig(key, val.toPlainString()));
    }
}
