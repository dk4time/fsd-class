package com.fsd.approvalworkflow.workflow.service;

import static org.springframework.data.mongodb.core.FindAndModifyOptions.options;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.service.AuditService;
import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.common.exception.ValidationException;
import com.fsd.approvalworkflow.request.dto.RequestResponse;
import com.fsd.approvalworkflow.request.mapper.RequestMapper;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.model.Decision;
import com.fsd.approvalworkflow.request.model.HistoryAction;
import com.fsd.approvalworkflow.request.model.HistoryEntry;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.request.model.Sla;
import com.fsd.approvalworkflow.request.model.UserRef;
import com.fsd.approvalworkflow.request.repository.RequestRepository;
import com.fsd.approvalworkflow.security.CurrentUser;
import com.fsd.approvalworkflow.security.CurrentUserProvider;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;
import com.fsd.approvalworkflow.workflow.config.WorkflowConfig;
import com.fsd.approvalworkflow.workflow.config.WorkflowConfigService;
import com.fsd.approvalworkflow.workflow.policy.WorkflowAction;
import com.fsd.approvalworkflow.workflow.policy.WorkflowPolicy;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * The state changes: submit, approve, reject, close, archive, reassign.
 *
 * Every transition is ONE guarded update (Stage 2, 05): the filter repeats the expected
 * status and version, so if anything changed since we loaded the request, nothing is
 * written and the caller gets 409. Rules are checked first by WorkflowPolicy.
 */
@Service
public class WorkflowService {

    private final RequestRepository requests;
    private final UserRepository users;
    private final MongoTemplate mongo;
    private final WorkflowPolicy policy;
    private final WorkflowConfigService config;
    private final ReviewerAssigner assigner;
    private final RequestMapper mapper;
    private final CurrentUserProvider currentUser;
    private final AuditService audit;
    private final Clock clock;

    public WorkflowService(RequestRepository requests, UserRepository users, MongoTemplate mongo, WorkflowPolicy policy,
                           WorkflowConfigService config, ReviewerAssigner assigner, RequestMapper mapper,
                           CurrentUserProvider currentUser, AuditService audit, Clock clock) {
        this.requests = requests;
        this.users = users;
        this.mongo = mongo;
        this.policy = policy;
        this.config = config;
        this.assigner = assigner;
        this.mapper = mapper;
        this.currentUser = currentUser;
        this.audit = audit;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- SUBMIT (T3, BR-06, FR-WF-02, FR-SLA-01)
    public RequestResponse submit(String id) {
        CurrentUser me = currentUser.get();
        ApprovalRequest request = load(id);
        policy.require(WorkflowAction.SUBMIT, request, me);
        WorkflowConfig cfg = config.current();

        // 1. Reserve an active-request slot: check and increment in ONE atomic update (BR-06)
        long reserved = mongo.updateFirst(
                query(where("_id").is(me.id()).and("activeRequestCount").lt(cfg.getMaxActiveRequestsPerUser())),
                new Update().inc("activeRequestCount", 1), User.class).getModifiedCount();
        if (reserved == 0) {
            throw new BusinessRuleException(ErrorCode.ACTIVE_REQUEST_LIMIT, "You already have " + cfg.getMaxActiveRequestsPerUser()
                    + " active request(s), the maximum allowed. Wait for a decision before submitting another.");
        }
        try {
            // 2. Reviewer + SLA, all from server data and server time
            UserRef reviewer = assigner.leastLoaded()
                    .orElseThrow(() -> new BusinessRuleException(ErrorCode.NO_REVIEWER_AVAILABLE, "No active reviewer is available right now"));
            Instant now = clock.instant();
            Instant dueAt = now.plus(config.slaFor(request.getPriority()));

            // 3. The transition itself
            ApprovalRequest saved = transition(request, new Update()
                    .set("status", RequestStatus.PENDING)
                    .set("submittedAt", now)
                    .set("assignedReviewer", reviewer)
                    .set("sla", new Sla(dueAt, false, null))
                    .push("history", entry(HistoryAction.SUBMITTED, request.getStatus(), RequestStatus.PENDING, me, null, now)), now);

            audit.record(AuditAction.REQUEST_SUBMITTED, me, AuditEntity.REQUEST, saved.getRequestNo(),
                    Map.of("assignedReviewer", reviewer.name(), "slaDueAt", dueAt));
            return respond(saved, me);
        } catch (RuntimeException e) {
            // Compensation: the request did not move, so give the slot back (Stage 2, 5.1)
            mongo.updateFirst(query(where("_id").is(me.id())), new Update().inc("activeRequestCount", -1), User.class);
            throw e;
        }
    }

    // ---------------------------------------------------------------- APPROVE / REJECT (T4, T5, T7, T8, BR-04, BR-07, BR-08)
    public RequestResponse approve(String id, String remarks) {
        return decide(id, WorkflowAction.APPROVE, blankToNull(remarks));
    }

    public RequestResponse reject(String id, String reason) {
        return decide(id, WorkflowAction.REJECT, reason);
    }

    private RequestResponse decide(String id, WorkflowAction action, String text) {
        CurrentUser me = currentUser.get();
        ApprovalRequest request = load(id);
        WorkflowPolicy.Rule rule = policy.require(action, request, me);
        Instant now = clock.instant();
        HistoryAction historyAction = action == WorkflowAction.APPROVE ? HistoryAction.APPROVED : HistoryAction.REJECTED;

        ApprovalRequest saved = transition(request, new Update()
                .set("status", rule.to())
                .set("decision", new Decision(rule.to(), me.toActor(), text, now))
                .push("history", entry(historyAction, request.getStatus(), rule.to(), me, text, now)), now);
        // Decided: no longer active, so free the creator's slot (BR-06). sla.breached is NOT touched (BR-09).
        mongo.updateFirst(query(where("_id").is(request.getCreatedBy().userId())), new Update().inc("activeRequestCount", -1), User.class);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("fromStatus", request.getStatus());
        if (text != null) details.put(action == WorkflowAction.REJECT ? "reason" : "remarks", text);
        audit.record(action == WorkflowAction.APPROVE ? AuditAction.REQUEST_APPROVED : AuditAction.REQUEST_REJECTED,
                me, AuditEntity.REQUEST, saved.getRequestNo(), details);
        return respond(saved, me);
    }

    // ---------------------------------------------------------------- CLOSE (T9, T10)
    public RequestResponse close(String id) {
        CurrentUser me = currentUser.get();
        ApprovalRequest request = load(id);
        policy.require(WorkflowAction.CLOSE, request, me);
        Instant now = clock.instant();
        ApprovalRequest saved = transition(request, new Update()
                .set("status", RequestStatus.CLOSED)
                .set("closedAt", now)
                .push("history", entry(HistoryAction.CLOSED, request.getStatus(), RequestStatus.CLOSED, me, null, now)), now);
        audit.record(AuditAction.REQUEST_CLOSED, me, AuditEntity.REQUEST, saved.getRequestNo(), Map.of("fromStatus", request.getStatus()));
        return respond(saved, me);
    }

    // ---------------------------------------------------------------- ARCHIVE (BR-11)
    public RequestResponse archive(String id) {
        CurrentUser me = currentUser.get();
        ApprovalRequest request = load(id);
        policy.require(WorkflowAction.ARCHIVE, request, me);
        Instant now = clock.instant();
        ApprovalRequest saved = transition(request, new Update()
                .set("archived", true)
                .set("archivedAt", now)
                .push("history", entry(HistoryAction.ARCHIVED, RequestStatus.CLOSED, RequestStatus.CLOSED, me, null, now)), now);
        audit.record(AuditAction.REQUEST_ARCHIVED, me, AuditEntity.REQUEST, saved.getRequestNo(), Map.of());
        return respond(saved, me);
    }

    // ---------------------------------------------------------------- REASSIGN (A-3)
    public RequestResponse reassign(String id, String reviewerId) {
        CurrentUser me = currentUser.get();
        ApprovalRequest request = load(id);
        policy.require(WorkflowAction.REASSIGN, request, me);
        User reviewer = users.findById(reviewerId)
                .filter(u -> u.getRole() == Role.REVIEWER && u.isActive())
                .orElseThrow(() -> new ValidationException("reviewerId", "Must be an active REVIEWER"));
        if (request.isAssignedTo(reviewerId)) {
            throw new ValidationException("reviewerId", "Request is already assigned to " + reviewer.getName());
        }
        UserRef to = new UserRef(reviewer.getId(), reviewer.getName());
        ApprovalRequest saved = transition(request, new Update().set("assignedReviewer", to), clock.instant());
        audit.record(AuditAction.REQUEST_REASSIGNED, me, AuditEntity.REQUEST, saved.getRequestNo(),
                Map.of("from", request.getAssignedReviewer().name(), "to", to.name())); // not a status change: audit only
        return respond(saved, me);
    }

    // ---------------------------------------------------------------- helpers

    /**
     * The guarded update: matches only if the status AND the version are still what we checked.
     * db.requests.findOneAndUpdate({_id, status, version}, {...update, $inc: {version: 1}}, {returnDocument: "after"})
     */
    private ApprovalRequest transition(ApprovalRequest request, Update update, Instant now) {
        ApprovalRequest saved = mongo.findAndModify(
                query(where("_id").is(request.getId()).and("status").is(request.getStatus()).and("version").is(request.getVersion())),
                update.set("updatedAt", now).inc("version", 1),
                options().returnNew(true),
                ApprovalRequest.class);
        if (saved == null) {
            throw new BusinessRuleException(ErrorCode.CONCURRENT_MODIFICATION,
                    "Request " + request.getRequestNo() + " was changed by someone else just now. Reload and try again.");
        }
        return saved;
    }

    private ApprovalRequest load(String id) {
        return requests.findById(id).filter(r -> !r.isDeleted()).orElseThrow(() -> new ResourceNotFoundException("Request", id));
    }

    private RequestResponse respond(ApprovalRequest saved, CurrentUser me) {
        return mapper.toResponse(saved, policy.allowedActions(saved, me));
    }

    private static HistoryEntry entry(HistoryAction action, RequestStatus from, RequestStatus to, CurrentUser me, String remarks, Instant at) {
        return new HistoryEntry(action, from, to, me.toActor(), remarks, at);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
