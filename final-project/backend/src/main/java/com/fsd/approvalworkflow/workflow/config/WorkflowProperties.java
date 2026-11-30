package com.fsd.approvalworkflow.workflow.config;

import java.time.temporal.ChronoUnit;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * app.workflow.* : technical settings that are NOT business rules (those live in workflow_config).
 *
 * slaUnit: HOURS in real use. The classroom demo starts with MINUTES, so "CRITICAL = 8"
 * means 8 minutes and an escalation can be shown live. The rule is identical; only the clock unit changes.
 */
@ConfigurationProperties(prefix = "app.workflow")
public record WorkflowProperties(ChronoUnit slaUnit) {

    public WorkflowProperties {
        if (slaUnit == null) {
            slaUnit = ChronoUnit.HOURS;
        }
        if (slaUnit != ChronoUnit.HOURS && slaUnit != ChronoUnit.MINUTES) {
            throw new IllegalArgumentException("app.workflow.sla-unit must be HOURS or MINUTES");
        }
    }
}
