package com.fsd.approvalworkflow.request.repository;

import com.fsd.approvalworkflow.request.model.ApprovalRequest;

import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Stage 3 had our own interface with save / findById / findAll / count.
 * Now Spring Data writes the implementation for us: MongoRepository already has those
 * methods (same names, same return types), so RequestService did not change.
 *
 * Simple lookups are derived from method names (Spring builds the query), e.g.:
 *     Optional<ApprovalRequest> findByRequestNo(String requestNo);
 * Dynamic search with optional filters lives in RequestSearchRepository (MongoTemplate + Criteria).
 */
public interface RequestRepository extends MongoRepository<ApprovalRequest, String>, RequestSearchRepository {

    boolean existsByRequestNo(String requestNo);
}
