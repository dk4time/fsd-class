package com.fsd.approvalworkflow.dashboard.dto;

import java.util.Map;

/** GET /api/dashboard/stats, counted inside the caller's scope (own / assigned / all). */
public record DashboardStats(
        long total,
        long breached,
        double avgDecisionHours,
        Map<String, Long> byStatus,
        Map<String, Long> byPriority) {
}
