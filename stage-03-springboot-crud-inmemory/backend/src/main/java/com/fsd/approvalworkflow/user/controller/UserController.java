package com.fsd.approvalworkflow.user.controller;

import java.util.List;

import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.http.HttpStatus;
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
 * HTTP layer only: read the input, validate its shape, call the service, wrap the result.
 * No business rules here. They live in UserService, where every caller is checked the same way.
 */
@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
public class UserController {

    /** Ids are 24 lowercase hex characters (the same format MongoDB uses from Stage 4). */
    private static final String ID_PATTERN = "^[0-9a-f]{24}$";
    private static final String ID_MESSAGE = "must be a 24-character hex id";

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @Operation(summary = "Create a user", description = "id and dates are set by the server. 409 EMAIL_EXISTS if the email is taken. Returns 201.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> create(@Valid @RequestBody UserPayload payload) {
        return ApiResponse.created("User created", service.create(payload));
    }

    @Operation(summary = "List users", description = "Optional filters by role and active flag. Sorted by name.")
    @GetMapping
    public ApiResponse<List<UserResponse>> list(
            @Parameter(description = "Optional role filter", example = "REVIEWER")
            @RequestParam(required = false) @ValueOfEnum(enumClass = Role.class) String role,
            @Parameter(description = "Optional active filter", example = "true")
            @RequestParam(required = false) Boolean active) {
        List<UserResponse> users = service.list(role == null ? null : Role.valueOf(role), active);
        return ApiResponse.ok(users.size() + " user(s) found", users);
    }

    @Operation(summary = "Get one user", description = "404 if it does not exist.")
    @GetMapping("/{id}")
    public ApiResponse<UserResponse> get(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        return ApiResponse.ok("User fetched", service.get(id));
    }

    @Operation(summary = "Update a user", description = "Replaces name, email and role; active is optional. 409 EMAIL_EXISTS if the new email is taken.")
    @PutMapping("/{id}")
    public ApiResponse<UserResponse> update(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id,
                                            @Valid @RequestBody UserPayload payload) {
        return ApiResponse.ok("User updated", service.update(id, payload));
    }

    @Operation(summary = "Delete a user", description = "Removes the user. 404 if it does not exist.")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        service.delete(id);
        return ApiResponse.ok("User deleted", null);
    }
}
