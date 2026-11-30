package com.fsd.approvalworkflow.security.jwt;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A logged-out token (FR-AUTH-04), in `revoked_tokens` (Stage 1, 03 §4.6).
 * The TTL index on expiresAt deletes the row once the token would have expired anyway,
 * so the collection never grows without limit.
 */
@Document(collection = "revoked_tokens")
public record RevokedToken(
        @Id String id,
        String jti,
        @Field(targetType = FieldType.OBJECT_ID) String userId,
        Instant revokedAt,
        Instant expiresAt) {
}
