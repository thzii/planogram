package com.planogram.planogrambackend.dashboard.repository;

import java.time.Instant;
import java.util.List;

public interface DashboardAggregationRepository {
    DashboardAggregation aggregate(String organizationId, List<String> storeIds,
                                   Instant createdFrom, Instant createdTo, String timeZone);
}
