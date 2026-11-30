package com.fsd.approvalworkflow.request.search;

import java.time.LocalDate;
import java.util.List;

import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.request.model.Category;
import com.fsd.approvalworkflow.request.model.Priority;
import com.fsd.approvalworkflow.request.model.RequestStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;

/**
 * (No @Schema examples here on purpose: Swagger would pre-fill them in "Try it out" and
 * every test call would silently be filtered.)
 *
 * Query parameters of GET /api/requests (Stage 1 contract, 04 §3.2). Every one is optional.
 * Spring binds ?status=PENDING,ESCALATED into a List automatically (comma-separated or repeated).
 * Paging and sorting (page, size, sort) are separate: they come in a Pageable.
 */
public record RequestSearchParams(

        @Schema(description = "Keyword in title/description (e.g. laptop), or a request number (e.g. REQ-2026-000003 or 000003)")
        @Size(max = 100, message = "Search text can be at most 100 characters")
        String q,

        @Schema(description = "Statuses, e.g. PENDING,ESCALATED")
        List<@ValueOfEnum(enumClass = RequestStatus.class) String> status,

        @Schema(description = "Priorities, e.g. HIGH,CRITICAL")
        List<@ValueOfEnum(enumClass = Priority.class) String> priority,

        @Schema(description = "Categories, e.g. IT")
        List<@ValueOfEnum(enumClass = Category.class) String> category,

        @Schema(description = "Created on or after this date, yyyy-MM-dd (UTC), e.g. 2026-11-01")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate from,

        @Schema(description = "Created on or before this date, inclusive, yyyy-MM-dd (UTC)")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate to,

        @Schema(description = "true = only SLA-breached requests, false = only not breached")
        Boolean breached,

        @Schema(description = "Show archived requests instead of active ones (default false)")
        Boolean archived) {

    /** Cross-field check: reported as field "dateRange". */
    @Schema(hidden = true)
    @AssertTrue(message = "'from' must be on or before 'to'")
    public boolean isDateRange() {
        return from == null || to == null || !from.isAfter(to);
    }
}
