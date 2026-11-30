package com.fsd.approvalworkflow.user.dto;

import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.user.model.Role;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/users and PUT /api/users/{id}: only the fields a client may set.
 *
 * Anything else in the JSON (id, createdAt, updatedAt, ...) is ignored, because this
 * record has no such field: the server owns those values.
 */
@Schema(description = "Fields a client can set on a user")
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

        @Schema(example = "USER", allowableValues = {"USER", "REVIEWER", "ADMIN"})
        @NotBlank(message = "Role is required")
        @ValueOfEnum(enumClass = Role.class)
        String role,

        @Schema(example = "true", description = "Optional. Create: defaults to true. Update: left unchanged when missing.")
        Boolean active) {
}
