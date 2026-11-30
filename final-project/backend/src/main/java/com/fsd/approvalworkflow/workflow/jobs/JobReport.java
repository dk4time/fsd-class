package com.fsd.approvalworkflow.workflow.jobs;

import java.time.Instant;
import java.util.List;

/** What one run of the jobs changed (request numbers per job). */
public record JobReport(Instant ranAt, List<String> escalated, List<String> autoClosed, List<String> autoArchived) {
}
