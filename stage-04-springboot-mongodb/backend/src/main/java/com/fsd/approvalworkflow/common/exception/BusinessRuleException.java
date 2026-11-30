package com.fsd.approvalworkflow.common.exception;

/** 409: the request is valid, but a business rule (BR-xx) does not allow it right now. */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
}
