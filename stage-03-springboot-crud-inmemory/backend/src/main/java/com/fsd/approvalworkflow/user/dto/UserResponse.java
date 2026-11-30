package com.fsd.approvalworkflow.user.dto;

import java.time.Instant;

import com.fsd.approvalworkflow.user.model.Role;

/** What the API returns for a user (the `data` of the envelope). */
public record UserResponse(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {
}
