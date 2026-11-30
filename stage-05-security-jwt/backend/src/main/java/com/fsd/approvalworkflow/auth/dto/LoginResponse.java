package com.fsd.approvalworkflow.auth.dto;

import java.time.Instant;

import com.fsd.approvalworkflow.user.dto.UserResponse;

/**
 * Returned by login. The same token is also set as an HttpOnly cookie.
 *   Browser apps (Stage 9): rely on the cookie and ignore accessToken (never put it in localStorage).
 *   Swagger, Postman, mobile apps: send accessToken as "Authorization: Bearer ...".
 */
public record LoginResponse(UserResponse user, String accessToken, Instant expiresAt) {
}
