package com.fsd.approvalworkflow.security.jwt;

import java.time.Instant;

/** A freshly signed token. jti is its unique id (used by logout). */
public record IssuedToken(String token, String jti, Instant expiresAt) {
}
