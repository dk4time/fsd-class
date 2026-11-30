package com.fsd.approvalworkflow.request.dto;

import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.request.model.Category;
import com.fsd.approvalworkflow.request.model.Priority;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/requests and PUT /api/requests/{id}.
 *
 * Only the fields a USER may set. Anything else in the JSON (status, createdBy,
 * requestNo, createdAt, ...) is ignored: the server owns those values (BR-12).
 */
@Schema(description = "Fields a USER can set on a request")
public record RequestPayload(

        @Schema(example = "New laptop for data team")
        @NotBlank(message = "Title is required")
        @Size(min = 5, max = 120, message = "Title must be 5 to 120 characters")
        String title,

        @Schema(example = "Replace two laptops older than five years used for model training.")
        @NotBlank(message = "Description is required")
        @Size(min = 10, max = 2000, message = "Description must be 10 to 2000 characters")
        String description,

        @Schema(example = "IT", allowableValues = {"FINANCE", "IT", "HR", "PROCUREMENT", "GENERAL"})
        @NotBlank(message = "Category is required")
        @ValueOfEnum(enumClass = Category.class)
        String category,

        @Schema(example = "HIGH", allowableValues = {"LOW", "MEDIUM", "HIGH", "CRITICAL"})
        @NotBlank(message = "Priority is required")
        @ValueOfEnum(enumClass = Priority.class)
        String priority,

        @Schema(description = "On PUT: the version you were shown. A different stored version means someone changed it since.")
        Long version) {
}
