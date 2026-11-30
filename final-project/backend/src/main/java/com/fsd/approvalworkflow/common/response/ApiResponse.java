package com.fsd.approvalworkflow.common.response;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fsd.approvalworkflow.common.exception.ErrorCode;

import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The common envelope for EVERY response, success or error (NFR-04).
 *
 * <pre>
 * { "success": true, "status": 200, "code": null, "message": "...", "data": {...},
 *   "errors": null, "timestamp": "2026-11-29T10:00:00Z", "path": "/api/requests" }
 * </pre>
 *
 * Controllers use {@link #ok} and {@link #created}; the GlobalExceptionHandler uses {@link #error}.
 * The frontend can always read {@code success}, {@code message} and {@code data} the same way.
 */
@JsonPropertyOrder({"success", "status", "code", "message", "data", "errors", "timestamp", "path"})
public record ApiResponse<T>(
        boolean success,
        int status,
        String code,
        String message,
        T data,
        List<FieldErrorDetail> errors,
        Instant timestamp,
        String path) {

    public static <T> ApiResponse<T> ok(String message, T data) {
        return success(HttpStatus.OK, message, data);
    }

    public static <T> ApiResponse<T> created(String message, T data) {
        return success(HttpStatus.CREATED, message, data);
    }

    public static ApiResponse<Void> error(ErrorCode code, String message, List<FieldErrorDetail> errors, String path) {
        return new ApiResponse<>(false, code.status().value(), code.name(), message, null, errors, Instant.now(), path);
    }

    private static <T> ApiResponse<T> success(HttpStatus status, String message, T data) {
        return new ApiResponse<>(true, status.value(), null, message, data, null, Instant.now(), currentPath());
    }

    /** The path of the HTTP request being handled, e.g. "/api/requests/6744...". */
    private static String currentPath() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest().getRequestURI();
        }
        return null;
    }
}
