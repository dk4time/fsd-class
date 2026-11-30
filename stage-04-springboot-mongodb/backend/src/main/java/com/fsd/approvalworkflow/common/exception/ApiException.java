package com.fsd.approvalworkflow.common.exception;

/**
 * Base class for every error we throw on purpose.
 * The GlobalExceptionHandler turns it into the common error response,
 * using the HTTP status that belongs to the {@link ErrorCode}.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage());
    }

    public ApiException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
