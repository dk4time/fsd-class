package com.fsd.approvalworkflow.user.dto;

import java.time.Instant;

import com.fsd.approvalworkflow.user.model.Role;

/** A user as the API shows it. There is no passwordHash here, so it can never be returned. */
public record UserResponse(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt,
        Long version) {
}
