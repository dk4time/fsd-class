package com.fsd.approvalworkflow.user.service;

import java.util.List;
import java.util.Set;

import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.common.exception.ValidationException;
import com.fsd.approvalworkflow.user.dto.RoleCount;
import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.mapper.UserMapper;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserFilter;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Same rules as Stage 3. What changed:
 *   - createdAt/updatedAt are set by Spring Data auditing on save(), so the Clock is no longer needed here
 *   - list() is a paged, filtered, sorted database query instead of filtering a Java list
 *   - stats() runs an aggregation pipeline
 */
@Service
public class UserService {

    /** API sort names that are allowed. Anything else (e.g. "passwordHash" in Stage 5) is refused. */
    private static final Set<String> SORTABLE = Set.of("name", "email", "role", "createdAt");

    private final UserRepository repository;
    private final UserMapper mapper;

    public UserService(UserRepository repository, UserMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    // ---------------------------------------------------------------- create
    public UserResponse create(UserPayload payload) {
        requireEmailFree(payload.email(), null);

        User user = new User();
        user.setActive(true);                 // default; the payload may override it
        mapper.applyPayload(payload, user);
        return mapper.toResponse(repository.save(user));   // auditing fills createdAt / updatedAt
    }

    // ---------------------------------------------------------------- list (filters + paging + sorting)
    public Page<UserResponse> list(UserFilter filter, Pageable pageable) {
        return repository.search(filter, withSafeSort(pageable)).map(mapper::toResponse);
    }

    // ---------------------------------------------------------------- stats
    public List<RoleCount> stats() {
        return repository.countByRole();
    }

    // ---------------------------------------------------------------- get
    public UserResponse get(String id) {
        return mapper.toResponse(load(id));
    }

    // ---------------------------------------------------------------- update
    public UserResponse update(String id, UserPayload payload) {
        User user = load(id);
        requireEmailFree(payload.email(), id);   // keeping your own email is fine

        mapper.applyPayload(payload, user);
        return mapper.toResponse(repository.save(user));
    }

    // ---------------------------------------------------------------- delete
    public void delete(String id) {
        load(id);                       // 404 if it does not exist
        repository.deleteById(id);
    }

    // ---------------------------------------------------------------- checks

    private User load(String id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    /**
     * BR-13: one account per email. This check gives a clear message in the normal case.
     * Two requests at the same millisecond can both pass it; the unique index uk_users_email
     * then rejects the second save (DuplicateKeyException -> 409 DUPLICATE_KEY).
     */
    private void requireEmailFree(String email, String ownId) {
        String normalized = UserMapper.normalizeEmail(email);
        repository.findByEmail(normalized)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "Email " + normalized + " is already registered");
                });
    }

    /** Only allow-listed sort fields, and always end with _id so pages never overlap. */
    private static Pageable withSafeSort(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new ValidationException("sort", "Cannot sort by '" + order.getProperty() + "'. Use one of: name, email, role, createdAt");
            }
        }
        Sort sort = (pageable.getSort().isSorted() ? pageable.getSort() : Sort.by("name")).and(Sort.by("id"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
