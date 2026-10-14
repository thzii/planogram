package com.planogram.planogrambackend.organization.dto;

import com.planogram.planogrambackend.organization.entity.RegistrationStatus;
import com.planogram.planogrambackend.organization.entity.SubscriptionPlan;
import java.time.LocalDateTime;

public record OrganizationRegistrationResponse(String registrationId, String orgName, String contactName,
        String contactEmail, String contactPhone, SubscriptionPlan requestedPlan, RegistrationStatus status,
        String rejectionReason, LocalDateTime createdAt, LocalDateTime reviewedAt) {}
