package com.fsd.approvalworkflow.workflow.config;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.service.AuditService;
import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ValidationException;
import com.fsd.approvalworkflow.request.model.Priority;
import com.fsd.approvalworkflow.security.CurrentUser;
import com.fsd.approvalworkflow.security.CurrentUserProvider;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/** Reads the rules on every use (never cached in a static field), so an ADMIN change applies at once. */
@Service
public class WorkflowConfigService {

    private final MongoTemplate mongo;
    private final WorkflowProperties props;
    private final CurrentUserProvider currentUser;
    private final AuditService audit;
    private final Clock clock;

    public WorkflowConfigService(MongoTemplate mongo, WorkflowProperties props, CurrentUserProvider currentUser,
                                 AuditService audit, Clock clock) {
        this.mongo = mongo;
        this.props = props;
        this.currentUser = currentUser;
        this.audit = audit;
        this.clock = clock;
    }

    public WorkflowConfig current() {
        WorkflowConfig config = mongo.findById(WorkflowConfig.ID, WorkflowConfig.class);
        return config != null ? config : mongo.insert(new WorkflowConfig()); // first start without sample data
    }

    /** SLA for a priority, in the configured unit (hours, or minutes in demo mode). */
    public Duration slaFor(Priority priority) {
        return Duration.of(current().getSlaHours().forPriority(priority), props.slaUnit());
    }

    public ConfigResponse get() {
        return toResponse(current());
    }

    public ConfigResponse update(ConfigPayload payload) {
        if (!payload.slaHours().isOrdered()) {
            throw new ValidationException("slaHours", "Must satisfy CRITICAL <= HIGH <= MEDIUM <= LOW");
        }
        WorkflowConfig config = current();
        if (payload.version() != null && !payload.version().equals(config.getVersion())) {
            throw new BusinessRuleException(ErrorCode.CONCURRENT_MODIFICATION, "The settings were changed by someone else. Reload and try again.");
        }
        Map<String, Object> before = snapshot(config);

        CurrentUser me = currentUser.get();
        config.setSlaHours(payload.slaHours());
        config.setMaxActiveRequestsPerUser(payload.maxActiveRequestsPerUser());
        config.setAutoCloseAfterDays(payload.autoCloseAfterDays());
        config.setArchiveAfterDays(payload.archiveAfterDays());
        config.setUpdatedBy(me.toUserRef());
        config.setUpdatedAt(clock.instant());
        WorkflowConfig saved = mongo.save(config);

        audit.record(AuditAction.CONFIG_UPDATED, me, AuditEntity.CONFIG, WorkflowConfig.ID, Map.of("before", before, "after", snapshot(saved)));
        return toResponse(saved);
    }

    private static Map<String, Object> snapshot(WorkflowConfig c) {
        return Map.of("slaHours", Map.of("CRITICAL", c.getSlaHours().CRITICAL(), "HIGH", c.getSlaHours().HIGH(),
                        "MEDIUM", c.getSlaHours().MEDIUM(), "LOW", c.getSlaHours().LOW()),
                "maxActiveRequestsPerUser", c.getMaxActiveRequestsPerUser(),
                "autoCloseAfterDays", c.getAutoCloseAfterDays(),
                "archiveAfterDays", c.getArchiveAfterDays());
    }

    private ConfigResponse toResponse(WorkflowConfig c) {
        return new ConfigResponse(c.getSlaHours(), props.slaUnit().name(), c.getMaxActiveRequestsPerUser(),
                c.getAutoCloseAfterDays(), c.getArchiveAfterDays(), c.getUpdatedBy(), c.getUpdatedAt(), c.getVersion());
    }
}
