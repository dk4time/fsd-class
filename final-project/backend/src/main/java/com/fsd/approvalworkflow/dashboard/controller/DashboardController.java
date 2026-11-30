package com.fsd.approvalworkflow.dashboard.controller;

import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.dashboard.dto.DashboardStats;
import com.fsd.approvalworkflow.dashboard.service.DashboardService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Dashboard")
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @Operation(summary = "Counts for the caller's dashboard",
            description = "USER: own requests. REVIEWER: assigned. ADMIN: all. Archived and deleted requests are not counted.")
    @GetMapping("/stats")
    public ApiResponse<DashboardStats> stats() {
        return ApiResponse.ok("Dashboard statistics", service.stats());
    }
}
