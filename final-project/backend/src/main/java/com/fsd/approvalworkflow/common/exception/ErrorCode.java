package com.fsd.approvalworkflow.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Every error the API can return, with its HTTP status.
 * The list matches the Stage 1 API contract (docs/04-api-contract.md §2), so the
 * frontend can switch on {@code code} instead of parsing messages.
 * Codes for later stages are already here so the contract stays in one place.
 */
public enum ErrorCode {

    // 400 - the client sent something invalid
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Malformed request"),

    // 401 - not logged in (Stage 5)
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication required"),
    BAD_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password"),

    // 403 - logged in, but not allowed
    FORBIDDEN_ACTION(HttpStatus.FORBIDDEN, "Your role is not allowed to perform this action"),
    NOT_OWNER(HttpStatus.FORBIDDEN, "You can only access your own requests"),
    NOT_ASSIGNED(HttpStatus.FORBIDDEN, "This request is not assigned to you"),
    ACCOUNT_INACTIVE(HttpStatus.FORBIDDEN, "This account is inactive"),

    // 404, 405, 415
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method not supported for this endpoint"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content type not supported; use application/json"),

    // 409 - business rule violations
    INVALID_TRANSITION(HttpStatus.CONFLICT, "This action is not allowed in the current status"),
    NOT_EDITABLE(HttpStatus.CONFLICT, "Only DRAFT requests can be changed"),
    REQUEST_FINALIZED(HttpStatus.CONFLICT, "Finalized requests cannot be modified"),
    ACTIVE_REQUEST_LIMIT(HttpStatus.CONFLICT, "Active request limit reached"),
    REQUEST_ARCHIVED(HttpStatus.CONFLICT, "Archived requests are read-only"),
    EMAIL_EXISTS(HttpStatus.CONFLICT, "Email is already registered"),
    SELF_MODIFICATION(HttpStatus.CONFLICT, "You cannot change your own role or status"),
    NO_REVIEWER_AVAILABLE(HttpStatus.CONFLICT, "No active reviewer is available"),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "The record was changed by someone else; reload and try again"),
    DUPLICATE_KEY(HttpStatus.CONFLICT, "A record with the same unique value already exists"),

    // 500
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on the server"),

    // 503 - a dependency (the database) is down
    DATABASE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "The database is not reachable; try again shortly");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
