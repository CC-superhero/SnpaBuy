package com.snapbuy.modules.operation.controller;

import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.operation.service.DashboardService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @PostMapping("/admin/dashboard")
    public Views.Dashboard dashboard() {
        return service.dashboard();
    }

    @PostMapping("/admin/dashboard/charts")
    public Views.DashboardAnalytics dashboardAnalytics() {
        return service.dashboardAnalytics();
    }
}
