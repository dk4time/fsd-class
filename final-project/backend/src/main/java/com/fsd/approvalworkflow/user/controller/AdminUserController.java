package com.fsd.approvalworkflow.user.controller;

import com.fsd.approvalworkflow.common.paging.PageResponse;
import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.user.dto.RoleChangePayload;
import com.fsd.approvalworkflow.user.dto.StatusChangePayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.search.UserSearchParams;
import com.fsd.approvalworkflow.user.service.AdminUserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.constraints.Pattern;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Two locks on the same door: SecurityConfig already limits /api/admin/** to ADMIN by URL,
 * and @PreAuthorize repeats it here, so the rule survives if someone changes the URL rules.
 */
@Tag(name = "Admin: users")
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService service;

    public AdminUserController(AdminUserService service) {
        this.service = service;
    }

    @Operation(summary = "List users (ADMIN)", description = "Filters: role, active, q. Sort: name, email, role, createdAt, lastLoginAt.")
    @GetMapping
    public ApiResponse<PageResponse<UserResponse>> list(
            @ParameterObject @Valid UserSearchParams params,
            @ParameterObject @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        PageResponse<UserResponse> page = service.list(params, pageable);
        return ApiResponse.ok(page.totalElements() + " user(s) found", page);
    }

    @Operation(summary = "One user (ADMIN)")
    @GetMapping("/{id}")
    public ApiResponse<UserResponse> get(@PathVariable @Pattern(regexp = "^[0-9a-f]{24}$", message = "must be a 24-character hex id") String id) {
        return ApiResponse.ok("User fetched", service.get(id));
    }

    @Operation(summary = "Change a user's role (ADMIN, audited, not yourself)")
    @PatchMapping("/{id}/role")
    public ApiResponse<UserResponse> changeRole(@PathVariable @Pattern(regexp = "^[0-9a-f]{24}$", message = "must be a 24-character hex id") String id,
                                                @Valid @RequestBody RoleChangePayload body) {
        return ApiResponse.ok("Role changed", service.changeRole(id, Role.valueOf(body.role())));
    }

    @Operation(summary = "Activate or deactivate a user (ADMIN, audited, not yourself)")
    @PatchMapping("/{id}/status")
    public ApiResponse<UserResponse> changeStatus(@PathVariable @Pattern(regexp = "^[0-9a-f]{24}$", message = "must be a 24-character hex id") String id,
                                                  @Valid @RequestBody StatusChangePayload body) {
        return ApiResponse.ok(body.active() ? "User activated" : "User deactivated", service.changeStatus(id, body.active()));
    }
}
