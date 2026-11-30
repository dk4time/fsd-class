package com.fsd.approvalworkflow.audit.service;

import java.time.LocalDate;
import java.util.List;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.common.validation.ValueOfEnum;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;

/** Filters for GET /api/admin/audit-logs (FR-AUD-02). All optional. */
public record AuditSearchParams(
        @Schema(description = "Actions, e.g. LOGIN_FAILED,REQUEST_APPROVED")
        List<@ValueOfEnum(enumClass = AuditAction.class) String> action,

        @Schema(description = "Only entries by this user id")
        @Pattern(regexp = "^[0-9a-f]{24}$", message = "must be a 24-character hex id")
        String actorId,

        @Schema(description = "USER, REQUEST, CONFIG or AUTH")
        @ValueOfEnum(enumClass = AuditEntity.class)
        String entityType,

        @Schema(description = "Entity id or request number, e.g. REQ-2026-000003")
        @Size(max = 40)
        String entityId,

        @Schema(description = "From this date (UTC), yyyy-MM-dd")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate from,

        @Schema(description = "Up to and including this date (UTC), yyyy-MM-dd")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate to) {
}
