package com.fsd.approvalworkflow.user.repository;

import com.fsd.approvalworkflow.user.model.Role;

/**
 * The optional filters of GET /api/users. A null value means "do not filter on this".
 *
 * @param role   only this role
 * @param active only active (true) or inactive (false) users
 * @param q      text that the name or the email must contain, ignoring case
 */
public record UserFilter(Role role, Boolean active, String q) {
}
