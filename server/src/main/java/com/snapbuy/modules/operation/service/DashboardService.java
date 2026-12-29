package com.snapbuy.modules.operation.service;

import com.snapbuy.common.dto.Views;

public interface DashboardService {
    Views.Dashboard dashboard();
    Views.DashboardAnalytics dashboardAnalytics();
}
