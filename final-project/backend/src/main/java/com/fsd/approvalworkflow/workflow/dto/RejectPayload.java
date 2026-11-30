package com.fsd.approvalworkflow.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of POST /reject. BR-04: a reason of at least 10 characters is mandatory. */
public record RejectPayload(
        @NotBlank(message = "A rejection reason is required")
        @Size(min = 10, max = 500, message = "Reason must be 10 to 500 characters")
        String reason) {

    public RejectPayload {
        reason = reason == null ? null : reason.trim();
    }
}
