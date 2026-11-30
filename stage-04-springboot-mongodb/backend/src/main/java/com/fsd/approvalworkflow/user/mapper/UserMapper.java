package com.fsd.approvalworkflow.user.mapper;

import java.util.Locale;

import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.stereotype.Component;

/**
 * Converts between DTOs (what the API sees) and the model (what we store).
 * Same as Stage 3, plus `version` in the response.
 */
@Component
public class UserMapper {

    /** Copies the client-editable fields from the payload onto the model. */
    public void applyPayload(UserPayload payload, User target) {
        target.setName(payload.name().trim());
        target.setEmail(normalizeEmail(payload.email()));
        target.setRole(Role.valueOf(payload.role())); // already checked by @ValueOfEnum
        if (payload.active() != null) {
            target.setActive(payload.active());
        }
    }

    public UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isActive(),
                u.getCreatedAt(), u.getUpdatedAt(), u.getVersion());
    }

    /** "  Asha@ApprovalFlow.TEST " and "asha@approvalflow.test" are the same account. */
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
