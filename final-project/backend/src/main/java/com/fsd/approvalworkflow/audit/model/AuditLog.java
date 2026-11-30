package com.fsd.approvalworkflow.audit.model;

import java.time.Instant;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One entry of the append-only audit log (BR-10). A record: immutable in Java too.
 * There is no updatedAt and no version, because nothing ever updates it.
 */
@Document(collection = "audit_logs")
public record AuditLog(
        @Id String id,
        AuditAction action,
        AuditActor actor,
        AuditEntity entityType,
        String entityId,
        Map<String, Object> details,
        Instant at) {
}
