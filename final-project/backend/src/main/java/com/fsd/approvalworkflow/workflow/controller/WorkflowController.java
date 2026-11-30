package com.fsd.approvalworkflow.workflow.controller;

import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.request.dto.RequestResponse;
import com.fsd.approvalworkflow.workflow.dto.DecisionPayload;
import com.fsd.approvalworkflow.workflow.dto.ReassignPayload;
import com.fsd.approvalworkflow.workflow.dto.RejectPayload;
import com.fsd.approvalworkflow.workflow.service.WorkflowService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * One endpoint per action, never a generic "PATCH status": each endpoint has exactly one
 * meaning, so a client cannot pick a target status (Stage 1, E2).
 */
@Tag(name = "Workflow")
@RestController
@RequestMapping("/api/requests/{id}")
public class WorkflowController {

    private static final String ID = "^[0-9a-f]{24}$";
    private static final String ID_MSG = "must be a 24-character hex id";

    private final WorkflowService service;

    public WorkflowController(WorkflowService service) {
        this.service = service;
    }

    @Operation(summary = "Submit a DRAFT (USER, owner)", description = "Assigns the least-loaded reviewer and sets the SLA due time. 409 ACTIVE_REQUEST_LIMIT if over the limit.")
    @PreAuthorize("hasRole('USER')")
    @PostMapping("/submit")
    public ApiResponse<RequestResponse> submit(@PathVariable @Pattern(regexp = ID, message = ID_MSG) String id) {
        return ApiResponse.ok("Request submitted", service.submit(id));
    }

    @Operation(summary = "Approve (REVIEWER: assigned PENDING; ADMIN: ESCALATED)")
    @PreAuthorize("hasAnyRole('REVIEWER','ADMIN')")
    @PostMapping("/approve")
    public ApiResponse<RequestResponse> approve(@PathVariable @Pattern(regexp = ID, message = ID_MSG) String id,
                                                @Valid @RequestBody(required = false) DecisionPayload body) {
        return ApiResponse.ok("Request approved", service.approve(id, body == null ? null : body.remarks()));
    }

    @Operation(summary = "Reject with a reason (REVIEWER: assigned PENDING; ADMIN: ESCALATED)")
    @PreAuthorize("hasAnyRole('REVIEWER','ADMIN')")
    @PostMapping("/reject")
    public ApiResponse<RequestResponse> reject(@PathVariable @Pattern(regexp = ID, message = ID_MSG) String id,
                                               @Valid @RequestBody RejectPayload body) {
        return ApiResponse.ok("Request rejected", service.reject(id, body.reason()));
    }

    @Operation(summary = "Close an APPROVED or REJECTED request (ADMIN)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/close")
    public ApiResponse<RequestResponse> close(@PathVariable @Pattern(regexp = ID, message = ID_MSG) String id) {
        return ApiResponse.ok("Request closed", service.close(id));
    }

    @Operation(summary = "Archive a CLOSED request (ADMIN). Read-only forever after.")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/archive")
    public ApiResponse<RequestResponse> archive(@PathVariable @Pattern(regexp = ID, message = ID_MSG) String id) {
        return ApiResponse.ok("Request archived", service.archive(id));
    }

    @Operation(summary = "Give a PENDING request to another reviewer (ADMIN)")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/reviewer")
    public ApiResponse<RequestResponse> reassign(@PathVariable @Pattern(regexp = ID, message = ID_MSG) String id,
                                                 @Valid @RequestBody ReassignPayload body) {
        return ApiResponse.ok("Reviewer changed", service.reassign(id, body.reviewerId()));
    }
}
