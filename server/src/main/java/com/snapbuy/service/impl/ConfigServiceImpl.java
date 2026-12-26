package com.snapbuy.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.BusinessConfig;
import com.snapbuy.repository.BusinessConfigRepository;
import com.snapbuy.service.ConfigService;
import com.snapbuy.service.CurrentUserService;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConfigServiceImpl implements ConfigService {
    private final BusinessConfigRepository configs;
    private final CurrentUserService currentUser;
    public ConfigServiceImpl(BusinessConfigRepository configs, CurrentUserService currentUser) {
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
        return new Views.SettingsView(value("purchasePointsPerYuan", "10"), value("invitePointsPerYuan", "0.01"),
                value("couponAmount", "50"));
    }

    @Override
    @Transactional
    public Views.SettingsView update(Requests.BusinessSettings input) {
        currentUser.requireAdmin();
        if (input.purchasePointsPerYuan() == null || input.purchasePointsPerYuan().signum() <= 0
                || input.invitePointsPerYuan() == null || input.invitePointsPerYuan().signum() < 0
                || input.couponAmount() == null || input.couponAmount().signum() <= 0) {
            throw new BusinessException("业务比例和优惠券面额需为有效正数");
        }
        set("purchasePointsPerYuan", input.purchasePointsPerYuan());
        set("invitePointsPerYuan", input.invitePointsPerYuan());
        set("couponAmount", input.couponAmount());
        return settings();
    }

    @Override
    public BigDecimal value(String key, String fallback) {
        return configs.findById(key).map(c -> new BigDecimal(c.getConfigValue())).orElse(new BigDecimal(fallback));
    }

    private void set(String key, BigDecimal val) {
        configs.insertOrUpdate(new BusinessConfig(key, val.toPlainString()));
    }
}
