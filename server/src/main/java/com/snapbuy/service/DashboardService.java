package com.snapbuy.service;

import com.snapbuy.dto.Views;

public interface DashboardService {
    Views.Dashboard dashboard();
    Views.DashboardAnalytics dashboardAnalytics();
}
