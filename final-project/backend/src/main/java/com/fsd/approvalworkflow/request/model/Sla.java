package com.fsd.approvalworkflow.request.model;

import java.time.Instant;

/** Set on submit (Stage 6). breached never goes back to false (BR-09). */
public record Sla(Instant dueAt, boolean breached, Instant breachedAt) {
}
