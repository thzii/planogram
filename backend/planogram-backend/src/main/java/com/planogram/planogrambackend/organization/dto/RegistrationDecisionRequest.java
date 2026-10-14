package com.planogram.planogrambackend.organization.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegistrationDecisionRequest {
    @Size(max = 1000) private String reason;
}
