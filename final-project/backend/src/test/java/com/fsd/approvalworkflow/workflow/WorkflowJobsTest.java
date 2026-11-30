package com.fsd.approvalworkflow.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import com.fsd.approvalworkflow.audit.repository.AuditLogRepository;
import com.fsd.approvalworkflow.common.database.DatabaseInitializer;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.request.repository.RequestRepository;
import com.fsd.approvalworkflow.workflow.jobs.JobReport;
import com.fsd.approvalworkflow.workflow.jobs.WorkflowJobs;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** SYSTEM transitions at a chosen server time, without waiting (Stage 1, T6/T9/T10, FR-SLA-02..04). */
@SpringBootTest
class WorkflowJobsTest {

    @Autowired private DatabaseInitializer database;
    @Autowired private WorkflowJobs jobs;
    @Autowired private RequestRepository requests;
    @Autowired private AuditLogRepository audit;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();
    }

    @Test
    void jobsEscalateCloseAndArchiveByServerTime() {
        long auditBefore = audit.count();
        JobReport report = jobs.runAll(Instant.parse("2026-12-05T00:00:00Z"));

        assertThat(report.escalated()).containsExactlyInAnyOrder("REQ-2026-000003", "REQ-2026-000009"); // due 30 Nov
        assertThat(report.autoClosed()).containsExactlyInAnyOrder("REQ-2026-000002", "REQ-2026-000006", "REQ-2026-000013");
        assertThat(report.autoArchived()).containsExactlyInAnyOrder("REQ-2026-000008", "REQ-2026-000011"); // closed before 5 Nov
        assertThat(audit.count()).isEqualTo(auditBefore + 7);

        ApprovalRequest escalated = requests.findById("6744c0a1f1a2b3c4d5e6f703").orElseThrow();
        assertThat(escalated.getStatus()).isEqualTo(RequestStatus.ESCALATED);
        assertThat(escalated.getSla().breached()).isTrue();
        assertThat(escalated.getHistory().getLast().performedBy().role()).isEqualTo("SYSTEM");
    }

    @Test
    void runningAgainChangesNothing() {
        Instant now = Instant.parse("2026-12-05T00:00:00Z");
        jobs.runAll(now);
        JobReport second = jobs.runAll(now);
        assertThat(second.escalated()).isEmpty();
        assertThat(second.autoClosed()).isEmpty();
        assertThat(second.autoArchived()).isEmpty();
    }

    @Test
    void nothingIsDueBeforeTheDeadline() {
        JobReport report = jobs.runAll(Instant.parse("2026-11-29T12:00:00Z")); // before both PENDING due dates
        assertThat(report.escalated()).isEmpty();
    }
}
