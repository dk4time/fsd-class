package com.fsd.approvalworkflow.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ReassignPayload(
        @NotBlank(message = "reviewerId is required")
        @Pattern(regexp = "^[0-9a-f]{24}$", message = "must be a 24-character hex id")
        String reviewerId) {
}
