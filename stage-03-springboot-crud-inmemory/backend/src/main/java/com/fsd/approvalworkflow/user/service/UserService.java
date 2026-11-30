package com.fsd.approvalworkflow.user.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.mapper.UserMapper;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.springframework.stereotype.Service;

/**
 * All business logic for users lives here, never in the controller.
 *
 * Rules in this stage:
 *   - the user must exist                          -> 404 NOT_FOUND
 *   - an email belongs to one account only (BR-13) -> 409 EMAIL_EXISTS
 *   - id, createdAt and updatedAt are set by the server, never by the client (BR-12)
 * The first failing check throws, and nothing is saved.
 */
@Service
public class UserService {

    private final UserRepository repository;
    private final UserMapper mapper;
    private final Clock clock;

    public UserService(UserRepository repository, UserMapper mapper, Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- create
    public UserResponse create(UserPayload payload) {
        requireEmailFree(payload.email(), null);

        Instant now = clock.instant();
        User user = new User();
        user.setActive(true);                 // default; the payload may override it
        mapper.applyPayload(payload, user);
        user.setCreatedAt(now);               // server-owned values
        user.setUpdatedAt(now);

        return mapper.toResponse(repository.save(user));
    }

    // ---------------------------------------------------------------- list (optional filters)
    public List<UserResponse> list(Role role, Boolean active) {
        return repository.findAll().stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> active == null || u.isActive() == active)
                .sorted(Comparator.comparing(User::getName))
                .map(mapper::toResponse)
                .toList();
        // Filtering a full list in Java is fine for a few records in memory.
        // Stage 4 moves filtering, sorting and paging into the MongoDB query.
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
        user.setUpdatedAt(clock.instant());
        return mapper.toResponse(repository.save(user));
    }

    // ---------------------------------------------------------------- delete
    public void delete(String id) {
        load(id);                       // 404 if it does not exist
        repository.deleteById(id);
        // A hard delete keeps this stage simple. The real project deactivates users instead
        // (active = false), so their old requests and audit entries still point to someone.
    }

    // ---------------------------------------------------------------- checks

    private User load(String id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    /** BR-13: one account per email, compared without case or spaces. */
    private void requireEmailFree(String email, String ownId) {
        String normalized = UserMapper.normalizeEmail(email);
        repository.findByEmail(normalized)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "Email " + normalized + " is already registered");
                });
    }
}
