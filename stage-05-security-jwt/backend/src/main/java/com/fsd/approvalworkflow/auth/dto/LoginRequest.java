package com.fsd.approvalworkflow.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** POST /api/auth/login. No format rules beyond "present": a wrong value simply fails to log in. */
public record LoginRequest(

        @Schema(example = "asha@approvalflow.test")
        @NotBlank(message = "Email is required")
        String email,

        @Schema(example = "Password@123")
        @NotBlank(message = "Password is required")
        String password) {

    /** Trim the email before validation (see RegisterRequest). Passwords are never trimmed. */
    public LoginRequest {
        email = email == null ? null : email.trim();
    }
}
