package com.planogram.planogrambackend.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiErrorResponse(
        String code,
        String message,
        String timestamp,
        String path,
        Map<String, String> fieldErrors
) {
}
