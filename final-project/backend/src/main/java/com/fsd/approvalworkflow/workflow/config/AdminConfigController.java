package com.fsd.approvalworkflow.workflow.config;

import com.fsd.approvalworkflow.common.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin: workflow settings")
@RestController
@RequestMapping("/api/admin/config")
@PreAuthorize("hasRole('ADMIN')")
public class AdminConfigController {

    private final WorkflowConfigService service;

    public AdminConfigController(WorkflowConfigService service) {
        this.service = service;
    }

    @Operation(summary = "Current workflow settings (ADMIN)")
    @GetMapping
    public ApiResponse<ConfigResponse> get() {
        return ApiResponse.ok("Workflow settings", service.get());
    }

    @Operation(summary = "Change workflow settings (ADMIN, audited)",
            description = "SLA per priority, active-request limit, auto-close and archive days. Applies to new submissions at once.")
    @PutMapping
    public ApiResponse<ConfigResponse> update(@Valid @RequestBody ConfigPayload payload) {
        return ApiResponse.ok("Settings saved", service.update(payload));
    }
}
