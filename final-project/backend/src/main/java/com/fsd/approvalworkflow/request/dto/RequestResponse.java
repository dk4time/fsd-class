package com.fsd.approvalworkflow.request.dto;

import java.time.Instant;
import java.util.List;

import com.fsd.approvalworkflow.request.model.Category;
import com.fsd.approvalworkflow.request.model.Decision;
import com.fsd.approvalworkflow.request.model.HistoryEntry;
import com.fsd.approvalworkflow.request.model.Priority;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.request.model.Sla;
import com.fsd.approvalworkflow.request.model.UserRef;
import com.fsd.approvalworkflow.workflow.policy.WorkflowAction;

/**
 * What the API returns for a request (the `data` of the envelope).
 *
 * Deliberately NOT returned: `deleted` and `deletedAt` (a deleted request is simply not found).
 * The small value records (UserRef, Sla, Decision, HistoryEntry) are reused as they are:
 * they are immutable and already have the shape the contract asks for.
 * `allowedActions`: what the CALLER may do now (FR-WF-04). The UI shows exactly these buttons.
 */
public record RequestResponse(
        String id,
        String requestNo,
        String title,
        String description,
        Category category,
        Priority priority,
        RequestStatus status,
        UserRef createdBy,
        UserRef assignedReviewer,
        Instant submittedAt,
        Sla sla,
        Decision decision,
        boolean archived,
        List<HistoryEntry> history,
        Instant createdAt,
        Instant updatedAt,
        Long version,
        List<WorkflowAction> allowedActions) {
}
