package com.fsd.approvalworkflow.request.model;

import java.time.Instant;

/** One status change. At most 6 per request, so they are embedded in the request (Stage 1, 03 §3). */
public record HistoryEntry(
        HistoryAction action,
        RequestStatus fromStatus,
        RequestStatus toStatus,
        Actor performedBy,
        String remarks,
        Instant at) {
}
