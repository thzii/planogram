package com.planogram.planogrambackend.organization.dto;

import com.planogram.planogrambackend.organization.entity.SubscriptionPlan;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class OrganizationRegistrationRequest {
    @NotBlank @Size(max = 255) private String orgName;
    @NotBlank @Size(max = 150) private String contactName;
    @NotBlank @Email @Size(max = 255) private String contactEmail;
    @Size(max = 30) private String contactPhone;
    private SubscriptionPlan requestedPlan = SubscriptionPlan.TRIAL;
}
