package com.fsd.approvalworkflow.security;

import com.fsd.approvalworkflow.user.model.Role;

/** The user making the current HTTP request. Comes from the verified JWT, never from the request body (BR-12). */
public record CurrentUser(String id, String name, String email, Role role) {

    public boolean hasRole(Role expected) {
        return role == expected;
    }
}
