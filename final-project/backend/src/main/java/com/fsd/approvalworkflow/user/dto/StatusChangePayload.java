package com.fsd.approvalworkflow.user.dto;

import jakarta.validation.constraints.NotNull;

public record StatusChangePayload(@NotNull(message = "active is required") Boolean active) {
}
