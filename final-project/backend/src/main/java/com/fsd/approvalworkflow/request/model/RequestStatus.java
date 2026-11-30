package com.fsd.approvalworkflow.request.model;

/** The six workflow statuses (Stage 1, 02-workflow-state-machine.md). */
public enum RequestStatus {
    DRAFT,
    PENDING,
    ESCALATED,
    APPROVED,
    REJECTED,
    CLOSED
}
