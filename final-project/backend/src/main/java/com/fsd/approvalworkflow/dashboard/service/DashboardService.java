package com.fsd.approvalworkflow.dashboard.service;

import com.fsd.approvalworkflow.dashboard.dto.DashboardStats;
import com.fsd.approvalworkflow.request.repository.RequestRepository;
import com.fsd.approvalworkflow.request.search.RequestFilter;
import com.fsd.approvalworkflow.security.CurrentUserProvider;

import org.springframework.stereotype.Service;

/** One pipeline for all roles: only the scope changes (Stage 2, 6.4). */
@Service
public class DashboardService {

    private final RequestRepository requests;
    private final CurrentUserProvider currentUser;

    public DashboardService(RequestRepository requests, CurrentUserProvider currentUser) {
        this.requests = requests;
        this.currentUser = currentUser;
    }

    public DashboardStats stats() {
        return requests.stats(RequestFilter.scopeOnly(currentUser.get()));
    }
}
