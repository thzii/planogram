package com.planogram.planogrambackend.inspection.repository;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@RequiredArgsConstructor
public class AnalysisSessionHistoryRepositoryImpl implements AnalysisSessionHistoryRepository {

    private static final Sort HISTORY_SORT = Sort.by(
            Sort.Order.desc("CreatedAt"),
            Sort.Order.desc("SessionID"));

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<AnalysisSession> findHistory(
            String orgId,
            Collection<String> accessibleStoreIds,
            String storeId,
            String planogramId,
            String status,
            Instant createdFrom,
            Instant createdTo,
            int page,
            int size) {
        Query countQuery = buildQuery(orgId, accessibleStoreIds, storeId, planogramId, status, createdFrom, createdTo);
        long total = mongoTemplate.count(countQuery, AnalysisSession.class);

        Query dataQuery = buildQuery(orgId, accessibleStoreIds, storeId, planogramId, status, createdFrom, createdTo)
                .with(HISTORY_SORT)
                .skip((long) page * size)
                .limit(size);
        applyLightweightProjection(dataQuery);
        List<AnalysisSession> sessions = mongoTemplate.find(dataQuery, AnalysisSession.class);
        return new PageImpl<>(sessions, PageRequest.of(page, size, HISTORY_SORT), total);
    }

    static Query buildQuery(
            String orgId,
            Collection<String> accessibleStoreIds,
            String storeId,
            String planogramId,
            String status,
            Instant createdFrom,
            Instant createdTo) {
        Criteria criteria = Criteria.where("Context.OrgID").is(orgId);
        Criteria storeCriteria = criteria.and("Context.StoreID");
        if (storeId != null) storeCriteria.is(storeId);
        else storeCriteria.in(accessibleStoreIds);
        if (planogramId != null) {
            criteria.and("Context.PlanogramID").is(planogramId);
        }
        if (status != null) {
            criteria.and("Status").is(status);
        }
        if (createdFrom != null || createdTo != null) {
            Criteria createdAt = criteria.and("CreatedAt");
            if (createdFrom != null) createdAt.gte(createdFrom);
            if (createdTo != null) createdAt.lte(createdTo);
        }
        return new Query(criteria);
    }

    private static void applyLightweightProjection(Query query) {
        query.fields()
                .include("SessionID")
                .include("Status")
                .include("CreatedAt")
                .include("CompletedAt")
                .include("failureReason")
                .include("Context")
                .include("InspectionSnapshot.snapshotVersion")
                .include("InspectionSnapshot.storeId")
                .include("InspectionSnapshot.storeName")
                .include("InspectionSnapshot.planogramId")
                .include("InspectionSnapshot.planogramName")
                .include("InspectionSnapshot.zoneCode")
                .include("InspectionSnapshot.zoneName")
                .include("complianceResult.modelVersion")
                .include("complianceResult.comparatorVersion")
                .include("complianceResult.blockComplianceStatus")
                .include("complianceResult.blockComplianceScore")
                .include("complianceResult.planogramComplianceScore")
                .include("complianceResult.planogramComplianceStatus")
                .include("complianceResult.decision")
                .include("complianceResult.reviewRequired")
                .include("complianceResult.quantityScore");
    }
}
