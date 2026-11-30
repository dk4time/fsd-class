package com.fsd.approvalworkflow.workflow.policy;

/**
 * Everything a user can do to a request. The API returns the allowed ones as
 * `allowedActions`, so the frontend shows exactly the buttons the backend will accept.
 */
public enum WorkflowAction {
    EDIT,
    DELETE,
    SUBMIT,
    APPROVE,
    REJECT,
    REASSIGN,
    CLOSE,
    ARCHIVE
}
