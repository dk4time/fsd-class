package com.fsd.approvalworkflow.workflow.config;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** PUT /api/admin/config. version: the one you were shown (optimistic locking, as in Stage 4 E6). */
public record ConfigPayload(
        @Valid @NotNull(message = "slaHours is required") SlaHours slaHours,
        @Min(value = 1, message = "must be at least 1") @Max(value = 10, message = "must be at most 10") int maxActiveRequestsPerUser,
        @Min(value = 1, message = "must be at least 1") @Max(value = 90, message = "must be at most 90") int autoCloseAfterDays,
        @Min(value = 1, message = "must be at least 1") @Max(value = 365, message = "must be at most 365") int archiveAfterDays,
        @Schema(description = "The version you loaded") Long version) {
}
