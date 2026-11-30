package com.fsd.approvalworkflow.request.dto;

import java.time.Instant;
import java.util.List;

import com.fsd.approvalworkflow.request.model.Category;
import com.fsd.approvalworkflow.request.model.Priority;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.request.model.Sla;
import com.fsd.approvalworkflow.request.model.UserRef;
import com.fsd.approvalworkflow.workflow.policy.WorkflowAction;

/**
 * One row of a list. Smaller than RequestResponse: no description, no history.
 * GET /api/requests/{id} still returns the full RequestResponse.
 */
public record RequestSummary(
        String id,
        String requestNo,
        String title,
        Category category,
        Priority priority,
        RequestStatus status,
        UserRef createdBy,
        UserRef assignedReviewer,
        Sla sla,
        boolean archived,
        Instant createdAt,
        Instant updatedAt,
        List<WorkflowAction> allowedActions) {
}
