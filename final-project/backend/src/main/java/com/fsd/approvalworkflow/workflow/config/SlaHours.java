package com.fsd.approvalworkflow.workflow.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fsd.approvalworkflow.request.model.Priority;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * SLA per priority, stored as { CRITICAL: 8, HIGH: 24, MEDIUM: 48, LOW: 72 } (A-5).
 * The component names are UPPER_CASE so the stored keys match the Stage 1 sample data.
 */
@SuppressWarnings("java:S116") // field names match the stored keys on purpose
public record SlaHours(
        @NotNull @Min(value = 1, message = "must be at least 1") @Max(value = 720, message = "must be at most 720") Integer CRITICAL,
        @NotNull @Min(value = 1, message = "must be at least 1") @Max(value = 720, message = "must be at most 720") Integer HIGH,
        @NotNull @Min(value = 1, message = "must be at least 1") @Max(value = 720, message = "must be at most 720") Integer MEDIUM,
        @NotNull @Min(value = 1, message = "must be at least 1") @Max(value = 720, message = "must be at most 720") Integer LOW) {

    public static final SlaHours DEFAULTS = new SlaHours(8, 24, 48, 72);

    public int forPriority(Priority p) {
        return switch (p) {
            case CRITICAL -> CRITICAL;
            case HIGH -> HIGH;
            case MEDIUM -> MEDIUM;
            case LOW -> LOW;
        };
    }

    /** A more urgent priority must never get more time than a less urgent one. (@JsonIgnore: a rule, not data.) */
    @JsonIgnore
    public boolean isOrdered() {
        return CRITICAL <= HIGH && HIGH <= MEDIUM && MEDIUM <= LOW;
    }
}
