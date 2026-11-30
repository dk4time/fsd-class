package com.fsd.approvalworkflow.common.exception;

/** 403: the caller is known but not allowed (wrong role, not the owner, not assigned). */
public class ForbiddenException extends ApiException {

    public ForbiddenException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
}
