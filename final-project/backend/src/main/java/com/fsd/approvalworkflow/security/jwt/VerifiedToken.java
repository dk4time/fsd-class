package com.fsd.approvalworkflow.security.jwt;

import java.time.Instant;

/** What we trust after the signature and expiry check passed: who (userId), which token (jti), until when. */
public record VerifiedToken(String userId, String jti, Instant expiresAt) {
}
