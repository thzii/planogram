package com.planogram.planogrambackend.common.error;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

/** User-facing errors are localized; stable codes and server logs are unchanged. */
public final class ErrorMessages {
    private static final Map<String, String> VI = load("/i18n/errors_vi.json");
    private static final Map<String, String> EN = load("/i18n/errors_en.json");
    private static final Map<String, String> DEFAULTS = Map.ofEntries(
            Map.entry("VALIDATION_FAILED", "One or more fields are invalid"),
            Map.entry("INVALID_REQUEST_BODY", "The request body is missing or invalid"),
            Map.entry("UNAUTHENTICATED", "Authentication is required"),
            Map.entry("ACCESS_DENIED", "Access is denied"),
            Map.entry("RESOURCE_NOT_FOUND", "The requested resource was not found"),
            Map.entry("DATA_CONFLICT", "The request conflicts with existing data"),
            Map.entry("BUSINESS_CONFLICT", "The request conflicts with the current resource state"),
            Map.entry("ENDPOINT_RETIRED", "This endpoint is no longer available"),
            Map.entry("INTERNAL_ERROR", "An unexpected error occurred"));
    private ErrorMessages() {}

    public static String language(HttpServletRequest request) {
        String header = request.getHeader("Accept-Language");
        try {
            Locale locale = Locale.lookup(Locale.LanguageRange.parse(header == null ? "en" : header),
                    List.of(Locale.ENGLISH, Locale.forLanguageTag("vi")));
            return locale != null && locale.getLanguage().equals("vi") ? "vi" : "en";
        } catch (IllegalArgumentException ignored) { return "en"; }
    }

    public static String message(String code, String message, String language) {
        if (message == null || message.isBlank()) message = DEFAULTS.getOrDefault(code, "The request is invalid");
        String english = EN.getOrDefault(message, message);
        if (!language.equals("vi")) return english;
        if (VI.containsKey(message)) return VI.get(message);
        if (VI.containsKey(english)) return VI.get(english);
        // Preserve identifiers in messages whose static prefix is known.
        for (var entry : VI.entrySet()) {
            if (entry.getKey().endsWith(" ") && english.startsWith(entry.getKey()))
                return entry.getValue() + english.substring(entry.getKey().length());
        }
        return VI.getOrDefault(DEFAULTS.getOrDefault(code, "The request is invalid"), "Yêu cầu không hợp lệ");
    }

    public static Map<String, String> fields(Map<String, String> fields, String language) {
        if (fields == null) return null;
        Map<String, String> localized = new LinkedHashMap<>();
        fields.forEach((field, value) -> localized.put(field, field(value, language)));
        return localized;
    }

    private static String field(String value, String language) {
        if (value == null) return language.equals("vi") ? "Thông tin không hợp lệ" : "Invalid value";
        if (!language.equals("vi")) return EN.getOrDefault(value, value);
        if (VI.containsKey(value)) return VI.get(value);
        var length = Pattern.compile("size must be between (\\d+) and (\\d+)").matcher(value);
        if (length.matches()) return "Độ dài phải từ " + length.group(1) + " đến " + length.group(2);
        var minimum = Pattern.compile("must be greater than or equal to (.+)").matcher(value);
        if (minimum.matches()) return "Giá trị phải lớn hơn hoặc bằng " + minimum.group(1);
        var maximum = Pattern.compile("must be less than or equal to (.+)").matcher(value);
        if (maximum.matches()) return "Giá trị phải nhỏ hơn hoặc bằng " + maximum.group(1);
        return "Thông tin không hợp lệ";
    }

    private static Map<String, String> load(String resource) {
        try (InputStream stream = ErrorMessages.class.getResourceAsStream(resource)) {
            if (stream == null) throw new IllegalStateException("Missing localization resource: " + resource);
            return new ObjectMapper().readValue(stream, new TypeReference<Map<String, String>>() {});
        } catch (java.io.IOException e) { throw new IllegalStateException("Invalid localization resource: " + resource, e); }
    }
}
