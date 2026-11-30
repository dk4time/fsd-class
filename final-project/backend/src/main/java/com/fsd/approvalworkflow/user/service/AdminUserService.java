package com.fsd.approvalworkflow.user.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.service.AuditService;
import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.common.exception.ValidationException;
import com.fsd.approvalworkflow.security.CurrentUser;
import com.fsd.approvalworkflow.security.CurrentUserProvider;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.common.paging.PageResponse;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.repository.UserRepository;
import com.fsd.approvalworkflow.user.search.UserSearchParams;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/** ADMIN user management: list, view, change role, activate/deactivate (FR-ADM-01, BR-14). */
@Service
public class AdminUserService {

    private static final Map<String, String> SORTABLE = Map.of(
            "name", "name", "email", "email", "role", "role", "createdAt", "createdAt", "lastLoginAt", "lastLoginAt");

    private final UserRepository users;
    private final CurrentUserProvider currentUser;
    private final AuditService audit;

    public AdminUserService(UserRepository users, CurrentUserProvider currentUser, AuditService audit) {
        this.users = users;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    public UserResponse get(String id) {
        return UserResponse.from(load(id));
    }

    public UserResponse changeRole(String id, Role role) {
        CurrentUser me = currentUser.get();
        User user = load(id);
        notSelf(me, user);
        Role before = user.getRole();
        if (before == role) {
            return UserResponse.from(user);
        }
        user.setRole(role); // takes effect on the user's next request: the JWT filter reads the role from the DB
        User saved = users.save(user);
        audit.record(AuditAction.USER_ROLE_CHANGED, me, AuditEntity.USER, id, Map.of("before", Map.of("role", before), "after", Map.of("role", role)));
        return UserResponse.from(saved);
    }

    public UserResponse changeStatus(String id, boolean active) {
        CurrentUser me = currentUser.get();
        User user = load(id);
        notSelf(me, user);
        if (user.isActive() == active) {
            return UserResponse.from(user);
        }
        user.setActive(active); // an inactive user's existing tokens stop working at once (Stage 5)
        User saved = users.save(user);
        audit.record(AuditAction.USER_STATUS_CHANGED, me, AuditEntity.USER, id,
                Map.of("before", Map.of("active", !active), "after", Map.of("active", active)));
        return UserResponse.from(saved);
    }

    /** BR-14: an ADMIN cannot demote or deactivate themselves (could lock everyone out). */
    private static void notSelf(CurrentUser me, User target) {
        if (me.id().equals(target.getId())) {
            throw new BusinessRuleException(ErrorCode.SELF_MODIFICATION, "You cannot change your own role or status");
        }
    }

    private User load(String id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    public PageResponse<UserResponse> list(UserSearchParams params, Pageable pageable) {
        Role role = params.role() == null ? null : Role.valueOf(params.role());
        String q = params.q() == null || params.q().isBlank() ? null : params.q().trim();
        return PageResponse.from(users.search(role, params.active(), q, safe(pageable)), UserResponse::from, pageable.getSort());
    }

    private Pageable safe(Pageable pageable) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order o : pageable.getSort()) {
            String field = SORTABLE.get(o.getProperty());
            if (field == null) {
                // The allow-list matters even more here: sorting by passwordHash leaks information about the hashes.
                throw new ValidationException("sort", "Cannot sort by '" + o.getProperty() + "'. Allowed: "
                        + String.join(", ", SORTABLE.keySet().stream().sorted().toList()));
            }
            orders.add(new Sort.Order(o.getDirection(), field));
        }
        orders.add(Sort.Order.asc("_id"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }
}
