package com.fsd.approvalworkflow.common.exception;

import java.util.List;

import com.fsd.approvalworkflow.common.response.FieldErrorDetail;

/**
 * 400 VALIDATION_FAILED raised by our own code (not by Bean Validation), with the same
 * errors[] list, e.g. "Cannot sort by 'password'".
 */
public class ValidationException extends ApiException {

    private final List<FieldErrorDetail> errors;

    public ValidationException(String field, String message) {
        super(ErrorCode.VALIDATION_FAILED, "Validation failed");
        this.errors = List.of(new FieldErrorDetail(field, message));
    }

    public List<FieldErrorDetail> getErrors() {
        return errors;
    }
}
