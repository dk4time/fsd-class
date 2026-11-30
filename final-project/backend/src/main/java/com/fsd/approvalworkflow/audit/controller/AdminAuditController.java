package com.fsd.approvalworkflow.audit.controller;

import com.fsd.approvalworkflow.audit.model.AuditLog;
import com.fsd.approvalworkflow.audit.service.AuditQueryService;
import com.fsd.approvalworkflow.audit.service.AuditSearchParams;
import com.fsd.approvalworkflow.common.paging.PageResponse;
import com.fsd.approvalworkflow.common.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only. There is deliberately no PUT, PATCH or DELETE here (BR-10). */
@Tag(name = "Admin: audit log")
@RestController
@RequestMapping("/api/admin/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAuditController {

    private final AuditQueryService service;

    public AdminAuditController(AuditQueryService service) {
        this.service = service;
    }

    @Operation(summary = "Search the audit log (ADMIN)", description = "Newest first. Filters: action, actorId, entityType, entityId, from, to.")
    @GetMapping
    public ApiResponse<PageResponse<AuditLog>> search(@ParameterObject @Valid AuditSearchParams params,
                                                      @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        PageResponse<AuditLog> page = service.search(params, pageable);
        return ApiResponse.ok(page.totalElements() + " audit entries", page);
    }
}
