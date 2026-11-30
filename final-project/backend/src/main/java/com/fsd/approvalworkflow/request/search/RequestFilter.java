package com.fsd.approvalworkflow.request.search;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import com.fsd.approvalworkflow.request.model.Category;
import com.fsd.approvalworkflow.request.model.Priority;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.security.CurrentUser;

/**
 * The search, already checked and converted to real types, plus the caller's scope.
 * The service decides WHAT may be seen (scope, defaults); the repository decides HOW to
 * query it (Criteria). The client can never widen the scope: ownerId and reviewerId come
 * from the current user, not from request parameters.
 */
public record RequestFilter(
        String ownerId,
        String reviewerId,
        List<RequestStatus> statuses,
        List<Priority> priorities,
        List<Category> categories,
        String keyword,
        Instant createdFrom,
        Instant createdBefore,
        Boolean breached,
        boolean archived) {

    /** Only the role scope (FR-REQ-04): USER own, REVIEWER assigned, ADMIN everything. Used by the dashboard. */
    public static RequestFilter scopeOnly(CurrentUser me) {
        return new RequestFilter(ownerOf(me), reviewerOf(me), List.of(), List.of(), List.of(), null, null, null, null, false);
    }

    static String ownerOf(CurrentUser me) {
        return switch (me.role()) {
            case USER -> me.id();
            case REVIEWER, ADMIN -> null;
        };
    }

    static String reviewerOf(CurrentUser me) {
        return switch (me.role()) {
            case REVIEWER -> me.id();
            case USER, ADMIN -> null;
        };
    }

    /** Dates are whole days in UTC. */
    public static RequestFilter of(CurrentUser me, RequestSearchParams p) {
        return new RequestFilter(
                ownerOf(me),
                reviewerOf(me),
                p.status() == null ? List.of() : p.status().stream().map(RequestStatus::valueOf).distinct().toList(),
                p.priority() == null ? List.of() : p.priority().stream().map(Priority::valueOf).distinct().toList(),
                p.category() == null ? List.of() : p.category().stream().map(Category::valueOf).distinct().toList(),
                p.q() == null || p.q().isBlank() ? null : p.q().trim(),
                p.from() == null ? null : p.from().atStartOfDay(ZoneOffset.UTC).toInstant(),
                p.to() == null ? null : p.to().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant(), // "to" is inclusive
                p.breached(),
                Boolean.TRUE.equals(p.archived()));
    }
}
