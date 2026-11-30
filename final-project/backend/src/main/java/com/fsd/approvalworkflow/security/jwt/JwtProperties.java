package com.fsd.approvalworkflow.security.jwt;

import java.time.Duration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * app.jwt.* in application.yml. Validated at startup: the app refuses to start with a
 * missing or short secret instead of running with a weak one (the secret itself is checked in JwtService).
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(

        /* HMAC key from the JWT_SECRET environment variable. Checked in JwtService, NOT with
           @NotBlank/@Size here: a failed property check prints the property's value in the
           startup log, and a secret must never be printed. */
        String secret,

        /* How long a token is valid, e.g. 60m, 8h. */
        @NotNull Duration expiration,

        @NotBlank String issuer,

        @Valid @NotNull Cookie cookie) {

    public record Cookie(
            @NotBlank String name,
            /* true in production (HTTPS). false only for http://localhost during development. */
            boolean secure,
            /* Lax (default) blocks the cookie on cross-site POSTs (CSRF protection). None is needed when the
               frontend runs on a different site (Stage 12) and requires secure=true. */
            @Pattern(regexp = "Strict|Lax|None") String sameSite) {
    }
}
