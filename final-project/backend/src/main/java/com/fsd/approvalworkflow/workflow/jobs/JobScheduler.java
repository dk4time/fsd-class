package com.fsd.approvalworkflow.workflow.jobs;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Runs WorkflowJobs on a timer. Switched off in tests (app.jobs.enabled=false), which call
 * WorkflowJobs.runAll(time) directly instead of waiting.
 *
 * Note: with two app instances, both would run the jobs. The guarded updates keep the data
 * correct, but production setups add a lock (e.g. ShedLock) so only one instance runs them.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.jobs", name = "enabled", havingValue = "true", matchIfMissing = true)
public class JobScheduler {

    private final WorkflowJobs jobs;

    public JobScheduler(WorkflowJobs jobs) {
        this.jobs = jobs;
    }

    @Scheduled(initialDelayString = "${app.jobs.initial-delay-ms:5000}", fixedDelayString = "${app.jobs.interval-ms:60000}")
    public void run() {
        jobs.runAll();
    }
}
