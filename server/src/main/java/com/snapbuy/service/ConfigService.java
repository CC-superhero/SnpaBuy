package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import java.math.BigDecimal;

public interface ConfigService {
    Views.SettingsView userSettings();

    Views.SettingsView adminSettings();

    Views.SettingsView settings();

    Views.SettingsView update(Requests.BusinessSettings input);

    BigDecimal value(String key, String fallback);
}
