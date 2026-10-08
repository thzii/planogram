package com.planogram.planogrambackend.auth.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UserStatusRequest {

    @NotNull(message = "isActive không được null")
    private Boolean isActive;
}