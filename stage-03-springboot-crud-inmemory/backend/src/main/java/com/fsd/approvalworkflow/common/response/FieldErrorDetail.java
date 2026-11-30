package com.fsd.approvalworkflow.common.response;

/** One invalid field (or query/path parameter) in a 400 VALIDATION_FAILED response. */
public record FieldErrorDetail(String field, String message) {
}
