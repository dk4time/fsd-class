package com.fsd.approvalworkflow.user.mapper;

import java.util.Locale;

import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.stereotype.Component;

/**
 * Same as Stage 4. The password is NOT copied here: hashing is a decision with a rule
 * (only when present, always BCrypt), so UserService does it.
 */
@Component
public class UserMapper {

    public void applyPayload(UserPayload payload, User target) {
        target.setName(payload.name().trim());
        target.setEmail(normalizeEmail(payload.email()));
        target.setRole(Role.valueOf(payload.role()));
        if (payload.active() != null) {
            target.setActive(payload.active());
        }
    }

    public UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isActive(),
                u.getLastLoginAt(), u.getCreatedAt(), u.getUpdatedAt(), u.getVersion());
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
