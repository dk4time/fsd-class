package com.fsd.approvalworkflow.request.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.service.AuditService;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ForbiddenException;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.common.exception.ValidationException;
import com.fsd.approvalworkflow.common.paging.PageResponse;
import com.fsd.approvalworkflow.request.dto.RequestPayload;
import com.fsd.approvalworkflow.request.dto.RequestResponse;
import com.fsd.approvalworkflow.request.dto.RequestSummary;
import com.fsd.approvalworkflow.request.mapper.RequestMapper;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.model.HistoryAction;
import com.fsd.approvalworkflow.request.model.HistoryEntry;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.request.repository.RequestRepository;
import com.fsd.approvalworkflow.request.search.RequestFilter;
import com.fsd.approvalworkflow.request.search.RequestSearchParams;
import com.fsd.approvalworkflow.security.CurrentUser;
import com.fsd.approvalworkflow.security.CurrentUserProvider;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.workflow.policy.WorkflowAction;
import com.fsd.approvalworkflow.workflow.policy.WorkflowPolicy;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Create, read, edit and delete requests. Status changes live in WorkflowService.
 * Permission rules for edit/delete come from the same WorkflowPolicy table, and every
 * response carries the caller's allowedActions.
 */
@Service
public class RequestService {

    /** API sort name -> stored field. Anything else is rejected. */
    private static final Map<String, String> SORTABLE = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "priority", "priorityRank",   // business order, not alphabetical
            "status", "status",
            "sla.dueAt", "sla.dueAt",
            "requestNo", "requestNo");

    private final RequestRepository repository;
    private final RequestMapper mapper;
    private final RequestNumberGenerator numberGenerator;
    private final CurrentUserProvider currentUser;
    private final WorkflowPolicy policy;
    private final AuditService audit;
    private final Clock clock;

    public RequestService(RequestRepository repository, RequestMapper mapper, RequestNumberGenerator numberGenerator,
                          CurrentUserProvider currentUser, WorkflowPolicy policy, AuditService audit, Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.numberGenerator = numberGenerator;
        this.currentUser = currentUser;
        this.policy = policy;
        this.audit = audit;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- create (T1)
    public RequestResponse create(RequestPayload payload) {
        CurrentUser me = currentUser.get();
        if (!me.hasRole(Role.USER)) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN_ACTION, "Only USERs can create requests");
        }
        Instant now = clock.instant();
        ApprovalRequest request = new ApprovalRequest();
        mapper.applyPayload(payload, request);
        request.setRequestNo(numberGenerator.next());
        request.setStatus(RequestStatus.DRAFT);
        request.setCreatedBy(me.toUserRef());
        request.addHistory(new HistoryEntry(HistoryAction.CREATED, null, RequestStatus.DRAFT, me.toActor(), null, now));

        ApprovalRequest saved = repository.save(request);
        audit.record(AuditAction.REQUEST_CREATED, me, AuditEntity.REQUEST, saved.getRequestNo(), Map.of("title", saved.getTitle()));
        return respond(saved, me);
    }

    // ---------------------------------------------------------------- list: search + filter + sort + page
    public PageResponse<RequestSummary> list(RequestSearchParams params, Pageable pageable) {
        CurrentUser me = currentUser.get();
        Page<ApprovalRequest> page = repository.search(RequestFilter.of(me, params), toMongoPageable(pageable));
        return PageResponse.from(page, r -> mapper.toSummary(r, policy.allowedActions(r, me)), pageable.getSort());
    }

    // ---------------------------------------------------------------- get + history
    public RequestResponse get(String id) {
        CurrentUser me = currentUser.get();
        return respond(loadVisible(id, me), me);
    }

    public List<HistoryEntry> history(String id) {
        return List.copyOf(loadVisible(id, currentUser.get()).getHistory());
    }

    // ---------------------------------------------------------------- update (T2, BR-03)
    public RequestResponse update(String id, RequestPayload payload) {
        CurrentUser me = currentUser.get();
        ApprovalRequest request = load(id);
        policy.require(WorkflowAction.EDIT, request, me);
        if (payload.version() != null && !payload.version().equals(request.getVersion())) {
            throw new com.fsd.approvalworkflow.common.exception.BusinessRuleException(ErrorCode.CONCURRENT_MODIFICATION,
                    "Request " + request.getRequestNo() + " was changed since you opened it. Reload and try again.");
        }
        List<String> changed = changedFields(request, payload);
        mapper.applyPayload(payload, request);
        ApprovalRequest saved = repository.save(request); // @Version rejects a concurrent save
        if (!changed.isEmpty()) {
            audit.record(AuditAction.REQUEST_UPDATED, me, AuditEntity.REQUEST, saved.getRequestNo(), Map.of("changedFields", changed));
        }
        return respond(saved, me);
    }

    // ---------------------------------------------------------------- delete (soft delete, FR-REQ-05)
    public void delete(String id) {
        CurrentUser me = currentUser.get();
        ApprovalRequest request = load(id);
        policy.require(WorkflowAction.DELETE, request, me);
        request.setDeleted(true);
        request.setDeletedAt(clock.instant());
        repository.save(request);
        audit.record(AuditAction.REQUEST_DELETED, me, AuditEntity.REQUEST, request.getRequestNo(), Map.of());
    }

    // ---------------------------------------------------------------- helpers

    private ApprovalRequest load(String id) {
        return repository.findById(id).filter(r -> !r.isDeleted()).orElseThrow(() -> new ResourceNotFoundException("Request", id));
    }

    /** Exists and is within the caller's scope (USER own, REVIEWER assigned, ADMIN all). */
    private ApprovalRequest loadVisible(String id, CurrentUser me) {
        ApprovalRequest request = load(id);
        switch (me.role()) {
            case USER -> {
                if (!request.isOwnedBy(me.id())) {
                    throw new ForbiddenException(ErrorCode.NOT_OWNER, "You can only access your own requests");
                }
            }
            case REVIEWER -> {
                if (!request.isAssignedTo(me.id())) {
                    throw new ForbiddenException(ErrorCode.NOT_ASSIGNED, "Request " + request.getRequestNo() + " is not assigned to you");
                }
            }
            case ADMIN -> { /* ADMIN sees everything */ }
        }
        return request;
    }

    private RequestResponse respond(ApprovalRequest r, CurrentUser me) {
        return mapper.toResponse(r, policy.allowedActions(r, me));
    }

    private static List<String> changedFields(ApprovalRequest r, RequestPayload p) {
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(r.getTitle(), p.title().trim())) changed.add("title");
        if (!Objects.equals(r.getDescription(), p.description().trim())) changed.add("description");
        if (!Objects.equals(r.getCategory().name(), p.category())) changed.add("category");
        if (!Objects.equals(r.getPriority().name(), p.priority())) changed.add("priority");
        return changed;
    }

    /** Sort allow-list, API names -> stored fields, plus _id as a tie-breaker. */
    private Pageable toMongoPageable(Pageable pageable) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String field = SORTABLE.get(order.getProperty());
            if (field == null) {
                throw new ValidationException("sort", "Cannot sort by '" + order.getProperty()
                        + "'. Allowed: " + String.join(", ", SORTABLE.keySet().stream().sorted().toList()));
            }
            orders.add(new Sort.Order(order.getDirection(), field));
        }
        orders.add(Sort.Order.desc("_id"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }
}
