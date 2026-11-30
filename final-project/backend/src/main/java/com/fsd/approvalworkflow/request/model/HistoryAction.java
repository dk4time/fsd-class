package com.fsd.approvalworkflow.request.model;

/** Status-changing events kept in the request's embedded history (edits go to the audit log instead). */
public enum HistoryAction {
    CREATED,
    SUBMITTED,
    ESCALATED,
    APPROVED,
    REJECTED,
    CLOSED,
    ARCHIVED
}
