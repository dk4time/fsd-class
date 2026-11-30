package com.fsd.approvalworkflow.workflow.config;

import java.time.Instant;

import com.fsd.approvalworkflow.request.model.UserRef;

/** slaUnit tells the UI whether the SLA numbers are hours or (demo) minutes. */
public record ConfigResponse(
        SlaHours slaHours,
        String slaUnit,
        int maxActiveRequestsPerUser,
        int autoCloseAfterDays,
        int archiveAfterDays,
        UserRef updatedBy,
        Instant updatedAt,
        Long version) {
}
