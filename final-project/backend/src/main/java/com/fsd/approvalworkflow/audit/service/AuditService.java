package com.fsd.approvalworkflow.audit.service;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditActor;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.model.AuditLog;
import com.fsd.approvalworkflow.audit.repository.AuditLogRepository;
import com.fsd.approvalworkflow.security.CurrentUser;

import org.springframework.stereotype.Service;

/** Writes audit entries (FR-AUD-01). Services call it right after a critical change succeeds. */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void record(AuditAction action, CurrentUser actor, AuditEntity entityType, String entityId, Map<String, ?> details) {
        write(action, new AuditActor(actor.id(), actor.email(), actor.role().name()), entityType, entityId, details);
    }

    public void system(AuditAction action, AuditEntity entityType, String entityId, Map<String, ?> details) {
        write(action, AuditActor.SYSTEM, entityType, entityId, details);
    }

    /** Failed logins: nobody is logged in, but we know which email was tried. */
    public void anonymous(AuditAction action, String email, AuditEntity entityType, String entityId, Map<String, ?> details) {
        write(action, new AuditActor(null, email, null), entityType, entityId, details);
    }

    private void write(AuditAction action, AuditActor actor, AuditEntity entityType, String entityId, Map<String, ?> details) {
        repository.save(new AuditLog(null, action, actor, entityType, entityId,
                details == null ? Map.of() : new LinkedHashMap<>(details), clock.instant()));
    }
}
