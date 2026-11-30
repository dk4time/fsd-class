package com.fsd.approvalworkflow.user.service;

import java.util.List;
import java.util.Set;

import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ForbiddenException;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.common.exception.ValidationException;
import com.fsd.approvalworkflow.security.CurrentUser;
import com.fsd.approvalworkflow.security.CurrentUserProvider;
import com.fsd.approvalworkflow.user.dto.RoleCount;
import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.mapper.UserMapper;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserFilter;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * The Stage 4 user service, now aware of WHO is calling (CurrentUserProvider).
 *
 * The controller's @PreAuthorize already decides which ROLE may call each method.
 * This class adds the checks that need the caller AND the record (layer 3):
 *   - a USER or REVIEWER may read only their own account          -> 403 NOT_OWNER
 *   - an ADMIN may not demote, deactivate or delete themselves      -> 409 SELF_MODIFICATION
 * plus the Stage 3 rule (one account per email) and password hashing.
 */
@Service
public class UserService {

    private static final Set<String> SORTABLE = Set.of("name", "email", "role", "createdAt", "lastLoginAt");

    private final UserRepository repository;
    private final UserMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserProvider currentUser;

    public UserService(UserRepository repository, UserMapper mapper, PasswordEncoder passwordEncoder, CurrentUserProvider currentUser) {
        this.repository = repository;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
    }

    // ---------------------------------------------------------------- create (ADMIN)
    public UserResponse create(UserPayload payload) {
        if (payload.password() == null) {
            throw new ValidationException("password", "Password is required when creating a user");
        }
        requireEmailFree(payload.email(), null);

        User user = new User();
        user.setActive(true);
        mapper.applyPayload(payload, user);
        user.setPasswordHash(passwordEncoder.encode(payload.password()));   // never store the plain password
        return mapper.toResponse(saveUnique(user));
    }

    // ---------------------------------------------------------------- list + stats (ADMIN)
    public Page<UserResponse> list(UserFilter filter, Pageable pageable) {
        return repository.search(filter, withSafeSort(pageable)).map(mapper::toResponse);
    }

    public List<RoleCount> stats() {
        return repository.countByRole();
    }

    // ---------------------------------------------------------------- get (ADMIN: anyone; others: only themselves)
    public UserResponse get(String id) {
        CurrentUser me = currentUser.get();
        if (!me.hasRole(Role.ADMIN) && !me.id().equals(id)) {
            throw new ForbiddenException(ErrorCode.NOT_OWNER, "You can only view your own account");
        }
        return mapper.toResponse(load(id));
    }

    // ---------------------------------------------------------------- update (ADMIN)
    public UserResponse update(String id, UserPayload payload) {
        User user = load(id);
        requireEmailFree(payload.email(), id);
        if (isMe(id)) {
            boolean staysActiveAdmin = Role.valueOf(payload.role()) == Role.ADMIN && (payload.active() == null || payload.active());
            if (!staysActiveAdmin) {
                throw new BusinessRuleException(ErrorCode.SELF_MODIFICATION, "You cannot remove your own ADMIN role or deactivate yourself");
            }
        }

        mapper.applyPayload(payload, user);
        if (payload.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(payload.password()));
        }
        return mapper.toResponse(saveUnique(user));
    }

    // ---------------------------------------------------------------- delete (ADMIN)
    public void delete(String id) {
        load(id);
        if (isMe(id)) {
            throw new BusinessRuleException(ErrorCode.SELF_MODIFICATION, "You cannot delete your own account");
        }
        repository.deleteById(id);
    }

    // ---------------------------------------------------------------- checks

    private boolean isMe(String id) {
        return currentUser.get().id().equals(id);
    }

    private User load(String id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    private void requireEmailFree(String email, String ownId) {
        String normalized = UserMapper.normalizeEmail(email);
        repository.findByEmail(normalized)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "Email " + normalized + " is already registered");
                });
    }

    /** The unique index caught a duplicate the check above missed (two requests at once): same answer. */
    private User saveUnique(User user) {
        try {
            return repository.save(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "Email " + user.getEmail() + " is already registered");
        }
    }

    /** Same as Stage 4. The allow-list matters even more now: sorting by passwordHash would leak information. */
    private static Pageable withSafeSort(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new ValidationException("sort", "Cannot sort by '" + order.getProperty() + "'. Use one of: name, email, role, createdAt, lastLoginAt");
            }
        }
        Sort sort = (pageable.getSort().isSorted() ? pageable.getSort() : Sort.by("name")).and(Sort.by("id"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
