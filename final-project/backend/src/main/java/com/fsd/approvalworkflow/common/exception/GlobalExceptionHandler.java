package com.fsd.approvalworkflow.common.exception;

import java.util.List;
import java.util.UUID;

import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.common.response.FieldErrorDetail;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Centralized error handling: every exception thrown by any controller or service ends up
 * here and leaves the API as the same {@link ApiResponse} error shape.
 *
 * Rule of thumb:
 *  - our own ApiException      -> its ErrorCode decides the status (404 / 403 / 409 ...)
 *  - Spring's own exceptions   -> mapped to 400 / 404 / 405 / 415 with a clear message
 *  - anything else             -> 500 with a reference id; the details go to the log only
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ------------------------------------------------------------------ our exceptions
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApi(ApiException ex, HttpServletRequest req) {
        log.debug("{} {} -> {}: {}", req.getMethod(), req.getRequestURI(), ex.getErrorCode(), ex.getMessage());
        return build(ex.getErrorCode(), ex.getMessage(), null, req);
    }

    /** Our own 400 with field errors (e.g. an unknown sort field). More specific than ApiException, so it wins. */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleOwnValidation(ValidationException ex, HttpServletRequest req) {
        return build(ErrorCode.VALIDATION_FAILED, ex.getMessage(), ex.getErrors(), req);
    }

    // ------------------------------------------------------------------ 400 validation
    /**
     * @Valid failed on a @RequestBody or on query parameters bound into an object
     * (RequestSearchParams): one entry per invalid field.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleBodyValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<FieldErrorDetail> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldErrorDetail(fe.getField(), friendlyMessage(fe)))
                .sorted((a, b) -> a.field().compareTo(b.field()))
                .toList();
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed", errors, req);
    }

    /**
     * Constraints on @RequestParam / @PathVariable failed (Spring 6.1+ built-in method validation).
     *
     * Careful: when a method has a constrained @PathVariable AND a @Valid @RequestBody
     * (e.g. PUT /api/requests/{id}), Spring validates them together and reports the body here
     * too, as ParameterErrors. Its field errors must be listed per field ("title"), not as one
     * error named after the parameter ("payload").
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleParamValidation(HandlerMethodValidationException ex, HttpServletRequest req) {
        List<FieldErrorDetail> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result instanceof ParameterErrors bodyErrors
                        ? bodyErrors.getFieldErrors().stream().map(fe -> new FieldErrorDetail(fe.getField(), friendlyMessage(fe)))
                        : result.getResolvableErrors().stream()
                                .map(err -> new FieldErrorDetail(result.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .sorted((a, b) -> a.field().compareTo(b.field()))
                .toList();
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed", errors, req);
    }

    /** Constraints checked by @Validated services (not used by controllers here, but handled for completeness). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest req) {
        List<FieldErrorDetail> errors = ex.getConstraintViolations().stream()
                .map(v -> new FieldErrorDetail(lastNode(v.getPropertyPath().toString()), v.getMessage()))
                .toList();
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed", errors, req);
    }

    // ------------------------------------------------------------------ 400 malformed input
    /** Body missing, not JSON, or a value of the wrong type (e.g. "title": {}). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(ErrorCode.MALFORMED_REQUEST, "Request body is missing or is not valid JSON", null, req);
    }

    /** A path or query parameter cannot be converted (e.g. ?page=abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        String message = "Parameter '" + ex.getName() + "' has an invalid value: " + ex.getValue();
        return build(ErrorCode.MALFORMED_REQUEST, message, null, req);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        return build(ErrorCode.MALFORMED_REQUEST, "Missing required parameter '" + ex.getParameterName() + "'", null, req);
    }

    /** A sort or query property that does not exist on the model (backup for the sort allow-list). */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiResponse<Void>> handlePropertyReference(PropertyReferenceException ex, HttpServletRequest req) {
        return build(ErrorCode.VALIDATION_FAILED, "Unknown property '" + ex.getPropertyName() + "'", null, req);
    }

    // ------------------------------------------------------------------ security (Stage 5)
    /**
     * @PreAuthorize failed inside a controller method. Unlike URL rules, this happens after
     * the controller was chosen, so it arrives here and not at RestAccessDeniedHandler.
     * Without this handler it would fall through to Exception -> 500.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        return build(ErrorCode.FORBIDDEN_ACTION, "Your role is not allowed to perform this action", null, req);
    }

    // ------------------------------------------------------------------ database (Stage 4)
    /** @Version check failed: someone saved this document after we read it. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest req) {
        return build(ErrorCode.CONCURRENT_MODIFICATION, ErrorCode.CONCURRENT_MODIFICATION.defaultMessage(), null, req);
    }

    /** A unique index rejected the write (MongoDB error 11000). */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateKey(DuplicateKeyException ex, HttpServletRequest req) {
        log.warn("Duplicate key on {} {}: {}", req.getMethod(), req.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return build(ErrorCode.DUPLICATE_KEY, ErrorCode.DUPLICATE_KEY.defaultMessage(), null, req);
    }

    /** MongoDB is down or unreachable (server selection timed out). */
    @ExceptionHandler(DataAccessResourceFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handleDatabaseDown(DataAccessResourceFailureException ex, HttpServletRequest req) {
        log.error("Database unavailable on {} {}: {}", req.getMethod(), req.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return build(ErrorCode.DATABASE_UNAVAILABLE, ErrorCode.DATABASE_UNAVAILABLE.defaultMessage(), null, req);
    }

    // ------------------------------------------------------------------ 404 / 405 / 415
    /** No controller matches the URL (e.g. GET /api/reqests). */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException ex, HttpServletRequest req) {
        return build(ErrorCode.NOT_FOUND, "No endpoint " + req.getMethod() + " " + req.getRequestURI(), null, req);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return build(ErrorCode.METHOD_NOT_ALLOWED, "Method " + ex.getMethod() + " is not supported for " + req.getRequestURI(), null, req);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        return build(ErrorCode.UNSUPPORTED_MEDIA_TYPE, ErrorCode.UNSUPPORTED_MEDIA_TYPE.defaultMessage(), null, req);
    }

    // ------------------------------------------------------------------ 500 everything else
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex, HttpServletRequest req) {
        String reference = UUID.randomUUID().toString().substring(0, 8);
        log.error("Unexpected error [ref {}] on {} {}", reference, req.getMethod(), req.getRequestURI(), ex);
        // Never send ex.getMessage() or a stack trace to the client: it can leak internals.
        return build(ErrorCode.INTERNAL_ERROR, "Something went wrong. Reference: " + reference, null, req);
    }

    // ------------------------------------------------------------------ helpers
    private ResponseEntity<ApiResponse<Void>> build(ErrorCode code, String message, List<FieldErrorDetail> errors, HttpServletRequest req) {
        return ResponseEntity.status(code.status()).body(ApiResponse.error(code, message, errors, req.getRequestURI()));
    }

    /** "page=abc" or "from=yesterday" fail while binding, before validation; the default message is too technical. */
    private static String friendlyMessage(FieldError fe) {
        if (fe.isBindingFailure()) {
            return "has an invalid value: " + fe.getRejectedValue();
        }
        return fe.getDefaultMessage();
    }

    private static String lastNode(String propertyPath) {
        int dot = propertyPath.lastIndexOf('.');
        return dot >= 0 ? propertyPath.substring(dot + 1) : propertyPath;
    }
}
