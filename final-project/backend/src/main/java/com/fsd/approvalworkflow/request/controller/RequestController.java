package com.fsd.approvalworkflow.request.controller;

import com.fsd.approvalworkflow.common.paging.PageResponse;
import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.request.dto.RequestPayload;
import com.fsd.approvalworkflow.request.dto.RequestResponse;
import com.fsd.approvalworkflow.request.dto.RequestSummary;
import com.fsd.approvalworkflow.request.model.HistoryEntry;
import java.util.List;
import com.fsd.approvalworkflow.request.search.RequestSearchParams;
import com.fsd.approvalworkflow.request.service.RequestService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP layer only: read the input, validate its shape, call the service, wrap the result.
 * No business rules here. They live in RequestService, where every caller is checked the same way.
 * @PreAuthorize is the per-endpoint role check (layer 2 of 3, see SecurityConfig).
 */
@Tag(name = "Requests")
@RestController
@RequestMapping("/api/requests")
public class RequestController {

    /** Ids are 24 lowercase hex characters (the same format MongoDB uses from Stage 4). */
    private static final String ID_PATTERN = "^[0-9a-f]{24}$";
    private static final String ID_MESSAGE = "must be a 24-character hex id";

    private final RequestService service;

    public RequestController(RequestService service) {
        this.service = service;
    }

    @Operation(summary = "Create a request (USER)",
            description = "Creates a DRAFT. requestNo, status, createdBy and dates are set by the server. Returns 201.")
    @PreAuthorize("hasRole('USER')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RequestResponse> create(@Valid @RequestBody RequestPayload payload) {
        return ApiResponse.created("Request created", service.create(payload));
    }

    @Operation(summary = "Search requests (scoped by role, paged)",
            description = """
                    USER: own requests. REVIEWER: assigned requests. ADMIN: all.

                    * **Filters** (all optional, combined with AND): `q`, `status`, `priority`, `category`, `from`, `to`, `breached`, `archived`
                    * **Paging:** `page` (0-based, default 0), `size` (default 10, max 100)
                    * **Sorting:** `sort=field,asc|desc`, repeatable. Fields: createdAt, updatedAt, priority, status, sla.dueAt, requestNo.
                      Default `createdAt,desc`.

                    Example: `?status=PENDING,ESCALATED&priority=HIGH,CRITICAL&sort=sla.dueAt,asc&page=0&size=10`
                    """)
    @GetMapping
    public ApiResponse<PageResponse<RequestSummary>> list(
            @ParameterObject @Valid RequestSearchParams params,
            @ParameterObject @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PageResponse<RequestSummary> page = service.list(params, pageable);
        return ApiResponse.ok(page.totalElements() + " request(s) found", page);
    }

    @Operation(summary = "Get one request", description = "404 if it does not exist; 403 if it is outside your scope.")
    @GetMapping("/{id}")
    public ApiResponse<RequestResponse> get(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        return ApiResponse.ok("Request fetched", service.get(id));
    }

    @Operation(summary = "Status history of one request", description = "Same scope rules as GET /{id}.")
    @GetMapping("/{id}/history")
    public ApiResponse<List<HistoryEntry>> history(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        return ApiResponse.ok("History fetched", service.history(id));
    }

    @Operation(summary = "Update a DRAFT (USER, owner)", description = "409 NOT_EDITABLE once the request has left DRAFT.")
    @PreAuthorize("hasRole('USER')")
    @PutMapping("/{id}")
    public ApiResponse<RequestResponse> update(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id,
                                               @Valid @RequestBody RequestPayload payload) {
        return ApiResponse.ok("Request updated", service.update(id, payload));
    }

    @Operation(summary = "Delete a DRAFT (USER, owner)",
            description = "Soft delete: the record stays stored with deleted=true and disappears from every list.")
    @PreAuthorize("hasRole('USER')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        service.delete(id);
        return ApiResponse.ok("Request deleted", null);
    }
}
