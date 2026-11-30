package com.fsd.approvalworkflow.user.dto;

import java.time.Instant;

import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;

/** A user as the API shows it. No passwordHash, ever. */
public record UserResponse(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        Instant lastLoginAt,
        Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isActive(), u.getLastLoginAt(), u.getCreatedAt());
    }
}
