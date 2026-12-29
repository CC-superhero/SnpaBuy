package com.snapbuy.modules.operation.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.operation.service.ConfigService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ConfigController {
    private final ConfigService service;

    public ConfigController(ConfigService service) {
        this.service = service;
    }

    @PostMapping("/user/settings")
    public Views.SettingsView settings() {
        return service.userSettings();
    }

    @PostMapping("/admin/settings")
    public Views.SettingsView adminSettings() {
        return service.adminSettings();
    }

    @PostMapping("/admin/settings/update")
    public Views.SettingsView updateSettings(@RequestBody Requests.BusinessSettings body) {
        return service.update(body);
    }
}
