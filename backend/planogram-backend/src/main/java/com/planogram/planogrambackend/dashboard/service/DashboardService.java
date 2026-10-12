package com.planogram.planogrambackend.dashboard.service;

import com.planogram.planogrambackend.dashboard.dto.DashboardOverviewResponse;

import java.time.Instant;

public interface DashboardService {
    DashboardOverviewResponse getOverview(Instant createdFrom, Instant createdTo,
                                          String storeId, String timeZone);
}
