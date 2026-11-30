package com.fsd.approvalworkflow.request.model;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Extended reference to a user (Stage 1, 03 §3): the id plus the name, so lists can show
 * "created by Asha Nair" without looking the user up.
 *
 * targetType = OBJECT_ID: the API and Java use a String, but MongoDB stores an ObjectId,
 * exactly like the sample data. Without it, Spring would store a String, and a query for
 * createdBy.userId would never match the ObjectIds already in the database.
 */
public record UserRef(
        @Field(targetType = FieldType.OBJECT_ID) String userId,
        String name) {
}
