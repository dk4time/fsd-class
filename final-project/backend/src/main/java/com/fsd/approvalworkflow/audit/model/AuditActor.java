package com.fsd.approvalworkflow.audit.model;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Who did it. role is "SYSTEM" for scheduled jobs; userId is null for SYSTEM and for failed logins. */
public record AuditActor(
        @Field(targetType = FieldType.OBJECT_ID) String userId,
        String email,
        String role) {

    public static final AuditActor SYSTEM = new AuditActor(null, null, "SYSTEM");
}
