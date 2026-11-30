package com.fsd.approvalworkflow.user.controller;

import java.util.List;

import com.fsd.approvalworkflow.common.paging.PageResponse;
import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.user.dto.RoleCount;
import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.repository.UserFilter;
import com.fsd.approvalworkflow.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The Stage 4 endpoints, now protected. Each method says which role may call it (@PreAuthorize, layer 2).
 * SecurityConfig adds the URL rules (layer 1); UserService checks the record itself (layer 3).
 *
 *   POST, PUT, DELETE, list, stats  ADMIN only
 *   GET /{id}                       any logged-in user, but only their own account unless ADMIN
 */
@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
public class UserController {

    private static final String ID_PATTERN = "^[0-9a-f]{24}$";
    private static final String ID_MESSAGE = "must be a 24-character hex id";

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @Operation(summary = "Create a user (ADMIN)", description = "Any role, with a password. 409 EMAIL_EXISTS if the email is taken. Returns 201.")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> create(@Valid @RequestBody UserPayload payload) {
        return ApiResponse.created("User created", service.create(payload));
    }

    @Operation(summary = "Search users, paged (ADMIN)",
            description = "Optional filters role, active and q (text in name or email). "
                    + "page starts at 0. sort is one of name, email, role, createdAt, lastLoginAt, e.g. sort=createdAt,desc.")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ApiResponse<PageResponse<UserResponse>> list(
            @Parameter(description = "Optional role filter", example = "USER")
            @RequestParam(required = false) @ValueOfEnum(enumClass = Role.class) String role,
            @Parameter(description = "Optional active filter", example = "true")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "Optional text the name or email must contain (ignores case)", example = "ra")
            @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        UserFilter filter = new UserFilter(role == null ? null : Role.valueOf(role), active, q);
        Page<UserResponse> page = service.list(filter, pageable);
        return ApiResponse.ok(page.getTotalElements() + " user(s) found", PageResponse.from(page, u -> u, pageable.getSort()));
    }

    @Operation(summary = "Users per role (ADMIN)", description = "An aggregation: total and active users for each role.")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/stats")
    public ApiResponse<List<RoleCount>> stats() {
        return ApiResponse.ok("User statistics", service.stats());
    }

    @Operation(summary = "Get one user", description = "ADMIN: any user. Others: only their own id, else 403 NOT_OWNER.")
    @GetMapping("/{id}")
    public ApiResponse<UserResponse> get(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        return ApiResponse.ok("User fetched", service.get(id));
    }

    @Operation(summary = "Update a user (ADMIN)", description = "password and active are optional. 409 SELF_MODIFICATION if you demote or deactivate yourself.")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ApiResponse<UserResponse> update(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id,
                                            @Valid @RequestBody UserPayload payload) {
        return ApiResponse.ok("User updated", service.update(id, payload));
    }

    @Operation(summary = "Delete a user (ADMIN)", description = "409 SELF_MODIFICATION for your own account.")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        service.delete(id);
        return ApiResponse.ok("User deleted", null);
    }
}
