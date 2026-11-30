package com.fsd.approvalworkflow.workflow.dto;

import jakarta.validation.constraints.Size;

/** Body of POST /approve. A note is optional. */
public record DecisionPayload(
        @Size(max = 500, message = "Remarks can be at most 500 characters") String remarks) {
}
