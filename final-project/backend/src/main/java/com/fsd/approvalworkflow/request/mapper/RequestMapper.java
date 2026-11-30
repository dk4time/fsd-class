package com.fsd.approvalworkflow.request.mapper;

import java.util.List;

import com.fsd.approvalworkflow.request.dto.RequestPayload;
import com.fsd.approvalworkflow.request.dto.RequestResponse;
import com.fsd.approvalworkflow.request.dto.RequestSummary;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.model.Category;
import com.fsd.approvalworkflow.request.model.Priority;
import com.fsd.approvalworkflow.workflow.policy.WorkflowAction;

import org.springframework.stereotype.Component;

/**
 * Converts between DTOs (what the API sees) and the model (what we store).
 * Written by hand so every line is visible; libraries like MapStruct generate this code.
 */
@Component
public class RequestMapper {

    /** Copies only the user-editable fields from the payload onto the model. */
    public void applyPayload(RequestPayload payload, ApprovalRequest target) {
        target.setTitle(payload.title().trim());
        target.setDescription(payload.description().trim());
        target.setCategory(Category.valueOf(payload.category())); // already validated by @ValueOfEnum
        target.setPriority(Priority.valueOf(payload.priority()));
    }

    public RequestResponse toResponse(ApprovalRequest r, List<WorkflowAction> allowedActions) {
        return new RequestResponse(
                r.getId(),
                r.getRequestNo(),
                r.getTitle(),
                r.getDescription(),
                r.getCategory(),
                r.getPriority(),
                r.getStatus(),
                r.getCreatedBy(),
                r.getAssignedReviewer(),
                r.getSubmittedAt(),
                r.getSla(),
                r.getDecision(),
                r.isArchived(),
                List.copyOf(r.getHistory()),
                r.getCreatedAt(),
                r.getUpdatedAt(),
                r.getVersion(),
                allowedActions);
    }

    public RequestSummary toSummary(ApprovalRequest r, List<WorkflowAction> allowedActions) {
        return new RequestSummary(
                r.getId(),
                r.getRequestNo(),
                r.getTitle(),
                r.getCategory(),
                r.getPriority(),
                r.getStatus(),
                r.getCreatedBy(),
                r.getAssignedReviewer(),
                r.getSla(),
                r.isArchived(),
                r.getCreatedAt(),
                r.getUpdatedAt(),
                allowedActions);
    }
}
