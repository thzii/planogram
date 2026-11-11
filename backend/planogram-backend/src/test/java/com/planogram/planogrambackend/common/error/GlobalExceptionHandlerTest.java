package com.planogram.planogrambackend.common.error;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

class GlobalExceptionHandlerTest {

    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new FixtureController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void languageChangesMessageButPreservesErrorCode() throws Exception {
        mvc.perform(get("/fixture/conflict").header("Accept-Language", "vi-VN, en;q=0.8"))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Language", "vi"))
                .andExpect(jsonPath("$.code").value("DUPLICATE_SKU"))
                .andExpect(jsonPath("$.message").value("Mã SKU đã tồn tại"));
        mvc.perform(get("/fixture/conflict").header("Accept-Language", "vi;q=0.5,en;q=0.9"))
                .andExpect(header().string("Content-Language", "en"))
                .andExpect(jsonPath("$.message").value("SKU code already exists"));
    }

    @Test
    void validationAndUnknownErrorsAreVietnameseWithoutInternalDetails() throws Exception {
        mvc.perform(post("/fixture/validation").header("Accept-Language", "vi")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.name").value("Không được để trống"));
        mvc.perform(get("/fixture/failure").header("Accept-Language", "vi"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message", not(containsString("password"))))
                .andExpect(jsonPath("$.message", not(containsString("unexpected"))));
    }

    @Test
    void validationUsesStableContractAndFieldErrors() throws Exception {
        mvc.perform(post("/fixture/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("One or more fields are invalid"))
                .andExpect(jsonPath("$.path").value("/fixture/validation"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void domainConflictKeepsSpecificCode() throws Exception {
        mvc.perform(get("/fixture/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_SKU"))
                .andExpect(jsonPath("$.message").value("SKU code already exists"));
    }

    @Test
    void responseStatusSupportsNotFoundAndRetiredEndpoints() throws Exception {
        mvc.perform(get("/fixture/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(get("/fixture/gone"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("ENDPOINT_RETIRED"));
    }

    @Test
    void invalidArgumentIsAClientErrorWithoutCatchingAllRuntimeExceptions() throws Exception {
        mvc.perform(get("/fixture/invalid-argument"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"))
                .andExpect(jsonPath("$.message").value("Reference image URLs must not be blank"));
    }

    @Test
    void unexpectedFailureDoesNotLeakInternalMessage() throws Exception {
        mvc.perform(get("/fixture/failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.message", not(containsString("password"))));
    }

    @RestController
    static class FixtureController {
        @PostMapping("/fixture/validation")
        void validation(@Valid @RequestBody FixtureRequest request) {
        }

        @GetMapping("/fixture/conflict")
        void conflict() {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_SKU", "SKU code already exists");
        }

        @GetMapping("/fixture/missing")
        void missing() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        }

        @GetMapping("/fixture/gone")
        void gone() {
            throw new ResponseStatusException(HttpStatus.GONE, "Legacy endpoint retired");
        }

        @GetMapping("/fixture/failure")
        void failure() {
            throw new IllegalStateException("jdbc password=secret");
        }

        @GetMapping("/fixture/invalid-argument")
        void invalidArgument() {
            throw new IllegalArgumentException("Reference image URLs must not be blank");
        }
    }

    record FixtureRequest(@NotBlank String name) {
    }
}
