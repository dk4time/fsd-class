package com.fsd.approvalworkflow.user.dto;

import java.time.Instant;

import com.fsd.approvalworkflow.user.model.Role;

/** What the API returns for a user (the `data` of the envelope, or one row of a page). */
public record UserResponse(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        Long version) {
}
