package com.planogram.planogrambackend.organization.dto;

import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import com.planogram.planogrambackend.organization.entity.SubscriptionPlan;
import java.time.LocalDateTime;

public record OrganizationResponse(String orgId, String orgName, String contactName, String contactEmail,
        String contactPhone, SubscriptionPlan subscriptionPlan, OrganizationStatus status,
        LocalDateTime createdAt, long userCount) {}
