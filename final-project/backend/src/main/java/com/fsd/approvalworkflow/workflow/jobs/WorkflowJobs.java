package com.fsd.approvalworkflow.workflow.jobs;

import static org.springframework.data.mongodb.core.FindAndModifyOptions.options;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.service.AuditService;
import com.fsd.approvalworkflow.request.model.Actor;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.model.HistoryAction;
import com.fsd.approvalworkflow.request.model.HistoryEntry;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.workflow.config.WorkflowConfig;
import com.fsd.approvalworkflow.workflow.config.WorkflowConfigService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The SYSTEM actor (Stage 1, §3): time-based transitions, always with SERVER time.
 *
 *   escalate      PENDING past sla.dueAt                    -> ESCALATED, sla.breached = true (BR-09, FR-SLA-02)
 *   auto-close    APPROVED/REJECTED decided N days ago      -> CLOSED                          (FR-SLA-03)
 *   auto-archive  CLOSED N days ago                         -> archived = true                 (FR-SLA-04)
 *
 * Pattern for each (Stage 2, 5.3): find candidates, then update each one with the SAME
 * condition in the filter, so a request decided a millisecond earlier is not touched.
 * Runs every app.jobs.interval-ms (JobScheduler); ADMIN can also trigger it.
 */
@Component
public class WorkflowJobs {

    private static final Logger log = LoggerFactory.getLogger(WorkflowJobs.class);

    private final MongoTemplate mongo;
    private final WorkflowConfigService config;
    private final AuditService audit;
    private final Clock clock;

    public WorkflowJobs(MongoTemplate mongo, WorkflowConfigService config, AuditService audit, Clock clock) {
        this.mongo = mongo;
        this.config = config;
        this.audit = audit;
        this.clock = clock;
    }

    public JobReport runAll() {
        return runAll(clock.instant());
    }

    /** "now" is a parameter so tests can run the jobs at any moment without waiting. */
    public synchronized JobReport runAll(Instant now) {
        WorkflowConfig cfg = config.current();
        JobReport report = new JobReport(now, escalate(now), autoClose(now, cfg), autoArchive(now, cfg));
        if (!report.escalated().isEmpty() || !report.autoClosed().isEmpty() || !report.autoArchived().isEmpty()) {
            log.info("Workflow jobs: escalated {}, auto-closed {}, auto-archived {}", report.escalated(), report.autoClosed(), report.autoArchived());
        }
        return report;
    }

    private List<String> escalate(Instant now) {
        Criteria overdue = where("status").is(RequestStatus.PENDING).and("sla.dueAt").lt(now).and("deleted").is(false);
        return apply(overdue, r -> new Update()
                        .set("status", RequestStatus.ESCALATED)
                        .set("escalatedAt", now)
                        .set("sla.breached", true)          // only ever set to true: a breach is permanent
                        .set("sla.breachedAt", now)
                        .push("history", new HistoryEntry(HistoryAction.ESCALATED, RequestStatus.PENDING, RequestStatus.ESCALATED,
                                Actor.SYSTEM, "SLA exceeded: no decision by " + r.getSla().dueAt(), now)),
                now, AuditAction.REQUEST_ESCALATED, r -> Map.of("slaDueAt", r.getSla().dueAt(), "reviewer", r.getAssignedReviewer().name()));
    }

    private List<String> autoClose(Instant now, WorkflowConfig cfg) {
        Instant decidedBefore = now.minus(Duration.ofDays(cfg.getAutoCloseAfterDays()));
        Criteria due = where("status").in(RequestStatus.APPROVED, RequestStatus.REJECTED).and("decision.at").lt(decidedBefore).and("deleted").is(false);
        return apply(due, r -> new Update()
                        .set("status", RequestStatus.CLOSED)
                        .set("closedAt", now)
                        .push("history", new HistoryEntry(HistoryAction.CLOSED, r.getStatus(), RequestStatus.CLOSED, Actor.SYSTEM,
                                "Auto-closed after " + cfg.getAutoCloseAfterDays() + " days", now)),
                now, AuditAction.REQUEST_CLOSED, r -> Map.of("fromStatus", r.getStatus(), "auto", true));
    }

    private List<String> autoArchive(Instant now, WorkflowConfig cfg) {
        Instant closedBefore = now.minus(Duration.ofDays(cfg.getArchiveAfterDays()));
        Criteria due = where("status").is(RequestStatus.CLOSED).and("archived").is(false).and("closedAt").lt(closedBefore).and("deleted").is(false);
        return apply(due, r -> new Update()
                        .set("archived", true)
                        .set("archivedAt", now)
                        .push("history", new HistoryEntry(HistoryAction.ARCHIVED, RequestStatus.CLOSED, RequestStatus.CLOSED, Actor.SYSTEM,
                                "Auto-archived after " + cfg.getArchiveAfterDays() + " days", now)),
                now, AuditAction.REQUEST_ARCHIVED, r -> Map.of("auto", true));
    }

    /** Find candidates, then update each with the same criteria + its version (guarded), and audit the ones that changed. */
    private List<String> apply(Criteria condition, java.util.function.Function<ApprovalRequest, Update> change, Instant now,
                               AuditAction auditAction, java.util.function.Function<ApprovalRequest, Map<String, ?>> details) {
        List<String> changed = new ArrayList<>();
        for (ApprovalRequest r : mongo.find(query(condition), ApprovalRequest.class)) {
            ApprovalRequest updated = mongo.findAndModify(
                    query(where("_id").is(r.getId()).and("version").is(r.getVersion())).addCriteria(condition),
                    change.apply(r).set("updatedAt", now).inc("version", 1),
                    options().returnNew(true), ApprovalRequest.class);
            if (updated != null) {
                audit.system(auditAction, AuditEntity.REQUEST, r.getRequestNo(), details.apply(r));
                changed.add(r.getRequestNo());
            }
        }
        return changed;
    }
}
