package com.fsd.approvalworkflow.user.dto;

import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.user.model.Role;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/users and PUT /api/users/{id} (ADMIN only). Same as Stage 4, plus `password`:
 *   create: required (the new user logs in with it)
 *   update: optional; when present, the password is reset
 */
@Schema(description = "Fields an ADMIN can set on a user")
public record UserPayload(

        @Schema(example = "Lakshmi Rao")
        @NotBlank(message = "Name is required")
        @Size(min = 2, max = 60, message = "Name must be 2 to 60 characters")
        String name,

        @Schema(example = "lakshmi@approvalflow.test")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 100, message = "Email must be at most 100 characters")
        String email,

        @Schema(example = "REVIEWER", allowableValues = {"USER", "REVIEWER", "ADMIN"})
        @NotBlank(message = "Role is required")
        @ValueOfEnum(enumClass = Role.class)
        String role,

        @Schema(example = "true", description = "Optional. Create: defaults to true. Update: left unchanged when missing.")
        Boolean active,

        @Schema(example = "Password@123", description = "Required on create, optional on update (resets the password).")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$",
                message = "Password must be 8 to 64 characters with at least one letter and one digit")
        String password) {
}
