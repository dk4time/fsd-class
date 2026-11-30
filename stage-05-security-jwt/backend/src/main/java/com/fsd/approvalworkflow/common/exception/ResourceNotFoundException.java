package com.fsd.approvalworkflow.common.exception;

/** 404: the record does not exist (or is soft-deleted, which looks the same to the client). */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String resource, String id) {
        super(ErrorCode.NOT_FOUND, resource + " not found: " + id);
    }
}
