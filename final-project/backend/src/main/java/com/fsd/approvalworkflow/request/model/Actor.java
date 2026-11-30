package com.fsd.approvalworkflow.request.model;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Who performed an action. role is a String because it can also be "SYSTEM" (scheduled jobs). */
public record Actor(
        @Field(targetType = FieldType.OBJECT_ID) String userId,
        String name,
        String role) {

    public static final Actor SYSTEM = new Actor(null, "System", "SYSTEM");
}
