package com.snapbuy.modules.operation.service;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import java.math.BigDecimal;

public interface ConfigService {
    Views.SettingsView userSettings();

    Views.SettingsView adminSettings();

    Views.SettingsView settings();

    Views.SettingsView update(Requests.BusinessSettings input);

    BigDecimal value(String key, String fallback);
}
