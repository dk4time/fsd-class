package com.fsd.approvalworkflow.workflow.policy;

import static com.fsd.approvalworkflow.request.model.RequestStatus.APPROVED;
import static com.fsd.approvalworkflow.request.model.RequestStatus.CLOSED;
import static com.fsd.approvalworkflow.request.model.RequestStatus.DRAFT;
import static com.fsd.approvalworkflow.request.model.RequestStatus.ESCALATED;
import static com.fsd.approvalworkflow.request.model.RequestStatus.PENDING;
import static com.fsd.approvalworkflow.request.model.RequestStatus.REJECTED;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.APPROVE;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.ARCHIVE;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.CLOSE;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.DELETE;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.EDIT;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.REASSIGN;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.REJECT;
import static com.fsd.approvalworkflow.workflow.policy.WorkflowAction.SUBMIT;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ForbiddenException;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.security.CurrentUser;
import com.fsd.approvalworkflow.user.model.Role;

import org.springframework.stereotype.Component;

/**
 * The transition table from Stage 1 (02-workflow-state-machine.md §3) as DATA, not as if-chains.
 * One table answers two questions:
 *   allowedActions(): which buttons may this user see on this request?
 *   require():        may this user do this action now? If not, which error (in the Stage 1 check order)?
 * SYSTEM transitions (escalate, auto-close, auto-archive) live in WorkflowJobs.
 */
@Component
public class WorkflowPolicy {

    /** One row of the transition table. */
    public record Rule(WorkflowAction action, Set<RequestStatus> from, RequestStatus to, Role role) {
    }

    static final List<Rule> RULES = List.of(
            new Rule(EDIT, EnumSet.of(DRAFT), DRAFT, Role.USER),                       // T2
            new Rule(DELETE, EnumSet.of(DRAFT), DRAFT, Role.USER),                     // soft delete
            new Rule(SUBMIT, EnumSet.of(DRAFT), PENDING, Role.USER),                   // T3
            new Rule(APPROVE, EnumSet.of(PENDING), APPROVED, Role.REVIEWER),           // T4
            new Rule(REJECT, EnumSet.of(PENDING), REJECTED, Role.REVIEWER),            // T5
            new Rule(APPROVE, EnumSet.of(ESCALATED), APPROVED, Role.ADMIN),            // T7
            new Rule(REJECT, EnumSet.of(ESCALATED), REJECTED, Role.ADMIN),             // T8
            new Rule(REASSIGN, EnumSet.of(PENDING), PENDING, Role.ADMIN),
            new Rule(CLOSE, EnumSet.of(APPROVED, REJECTED), CLOSED, Role.ADMIN),       // T9, T10
            new Rule(ARCHIVE, EnumSet.of(CLOSED), CLOSED, Role.ADMIN));

    public List<WorkflowAction> allowedActions(ApprovalRequest request, CurrentUser me) {
        if (request.isDeleted() || request.isArchived()) {
            return List.of();
        }
        return RULES.stream()
                .filter(rule -> rule.role() == me.role())
                .filter(rule -> rule.from().contains(request.getStatus()))
                .filter(rule -> inScope(request, me))
                .map(Rule::action)
                .distinct()
                .toList();
    }

    /**
     * Throws the first failing check, in the Stage 1 order:
     * role -> scope (owner / assigned) -> archived -> current status. Returns the matching rule.
     */
    public Rule require(WorkflowAction action, ApprovalRequest request, CurrentUser me) {
        List<Rule> forMyRole = RULES.stream().filter(r -> r.action() == action && r.role() == me.role()).toList();
        if (forMyRole.isEmpty()) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN_ACTION, "A " + me.role() + " cannot " + verb(action) + " requests");
        }
        if (me.role() == Role.USER && !request.isOwnedBy(me.id())) {
            throw new ForbiddenException(ErrorCode.NOT_OWNER, "You can only access your own requests");
        }
        if (me.role() == Role.REVIEWER && !request.isAssignedTo(me.id())) {
            throw new ForbiddenException(ErrorCode.NOT_ASSIGNED, "Request " + request.getRequestNo() + " is not assigned to you");
        }
        if (request.isArchived()) {
            throw new BusinessRuleException(ErrorCode.REQUEST_ARCHIVED, "Request " + request.getRequestNo() + " is archived and read-only");
        }
        return forMyRole.stream()
                .filter(r -> r.from().contains(request.getStatus()))
                .findFirst()
                .orElseThrow(() -> statusError(action, request, me));
    }

    private RuntimeException statusError(WorkflowAction action, ApprovalRequest request, CurrentUser me) {
        String no = request.getRequestNo();
        RequestStatus status = request.getStatus();
        if (action == EDIT || action == DELETE) {
            return new BusinessRuleException(ErrorCode.NOT_EDITABLE, "Request " + no + " is " + status + "; only DRAFT requests can be changed");
        }
        if (me.role() == Role.REVIEWER && status == ESCALATED) { // BR-08
            return new ForbiddenException(ErrorCode.FORBIDDEN_ACTION, "Request " + no + " was escalated; only an ADMIN can decide it now");
        }
        if ((action == APPROVE || action == REJECT) && (status == APPROVED || status == REJECTED || status == CLOSED)) { // BR-05
            return new BusinessRuleException(ErrorCode.REQUEST_FINALIZED, "Request " + no + " was already decided (" + status + ")");
        }
        return new BusinessRuleException(ErrorCode.INVALID_TRANSITION,
                "Cannot " + verb(action) + " request " + no + " while it is " + status); // BR-01
    }

    private static boolean inScope(ApprovalRequest request, CurrentUser me) {
        return switch (me.role()) {
            case USER -> request.isOwnedBy(me.id());
            case REVIEWER -> request.isAssignedTo(me.id());
            case ADMIN -> true;
        };
    }

    private static String verb(WorkflowAction action) {
        return action.name().toLowerCase();
    }
}
