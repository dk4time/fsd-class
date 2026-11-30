package com.fsd.approvalworkflow.user.dto;

import com.fsd.approvalworkflow.user.model.Role;

/** One row of GET /api/users/stats: how many users have this role, and how many of them are active. */
public record RoleCount(Role role, long total, long active) {
}
