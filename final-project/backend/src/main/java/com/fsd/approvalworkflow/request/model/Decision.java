package com.fsd.approvalworkflow.request.model;

import java.time.Instant;

/** The approve/reject decision (Stage 6). outcome is APPROVED or REJECTED. */
public record Decision(RequestStatus outcome, Actor by, String reason, Instant at) {
}
