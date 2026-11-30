package com.fsd.approvalworkflow.request.repository;

import com.fsd.approvalworkflow.dashboard.dto.DashboardStats;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.search.RequestFilter;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Custom queries that a method name cannot express. Spring Data finds the implementation
 * by name: RequestSearchRepository + "Impl" = RequestSearchRepositoryImpl.
 */
public interface RequestSearchRepository {

    /** Dynamic filters + paging + sorting. Lists do not need description or history, so those are not loaded. */
    Page<ApprovalRequest> search(RequestFilter filter, Pageable pageable);

    /** The Stage 2 dashboard pipeline (6.4) in Java. */
    DashboardStats stats(RequestFilter scope);
}
