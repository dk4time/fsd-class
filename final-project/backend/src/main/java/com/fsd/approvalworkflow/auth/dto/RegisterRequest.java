package com.fsd.approvalworkflow.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * POST /api/auth/register. There is no role field: every new account is a USER (FR-AUTH-01).
 * A "role": "ADMIN" in the JSON is simply ignored.
 */
public record RegisterRequest(

        @Schema(example = "Lakshmi Rao")
        @NotBlank(message = "Name is required")
        @Size(min = 2, max = 60, message = "Name must be 2 to 60 characters")
        String name,

        @Schema(example = "lakshmi@approvalflow.test")
        @NotBlank(message = "Email is required")
        @Email(message = "Email is not valid")
        @Size(max = 254, message = "Email is too long")
        String email,

        @Schema(example = "Password@123")
        @NotBlank(message = "Password is required")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$",
                message = "Password must be 8 to 64 characters with at least one letter and one digit")
        String password) {

    /**
     * Compact constructor: runs when Jackson creates the record, BEFORE validation.
     * "  Asha@Mail.com " from a copy-paste becomes "Asha@Mail.com" and passes @Email.
     * (Lowercasing happens in the service, which owns the rule "emails are stored lowercase".)
     */
    public RegisterRequest {
        name = name == null ? null : name.trim();
        email = email == null ? null : email.trim();
    }
}
