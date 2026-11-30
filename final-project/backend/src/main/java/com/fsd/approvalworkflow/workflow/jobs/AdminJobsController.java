package com.fsd.approvalworkflow.workflow.jobs;

import com.fsd.approvalworkflow.common.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin: workflow settings")
@RestController
@RequestMapping("/api/admin/jobs")
@PreAuthorize("hasRole('ADMIN')")
public class AdminJobsController {

    private final WorkflowJobs jobs;

    public AdminJobsController(WorkflowJobs jobs) {
        this.jobs = jobs;
    }

    @Operation(summary = "Run escalation / auto-close / auto-archive now (ADMIN)", description = "Uses server time, like the timer does.")
    @PostMapping("/run")
    public ApiResponse<JobReport> run() {
        return ApiResponse.ok("Jobs finished", jobs.runAll());
    }
}
