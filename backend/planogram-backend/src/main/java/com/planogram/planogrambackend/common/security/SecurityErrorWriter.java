package com.planogram.planogrambackend.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.planogram.planogrambackend.common.error.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.time.Instant;

final class SecurityErrorWriter {

    private static final ObjectMapper JSON = new ObjectMapper();

    private SecurityErrorWriter() {
    }

    static void write(HttpServletRequest request, HttpServletResponse response,
                      int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        JSON.writeValue(response.getOutputStream(), new ApiErrorResponse(
                code,
                message,
                Instant.now().toString(),
                request.getRequestURI(),
                null
        ));
    }
}
