package com.fsd.approvalworkflow.audit.repository;

import com.fsd.approvalworkflow.audit.model.AuditLog;

import org.springframework.data.repository.Repository;

/**
 * BR-10 in code: this extends the bare Repository, not MongoRepository, so it has NO
 * delete and no update methods. The only write is insert. (Reads go through AuditQueryService.)
 * Stage 7's docs also show a database user that has only insert + find on this collection.
 */
public interface AuditLogRepository extends Repository<AuditLog, String> {

    AuditLog save(AuditLog entry);

    long count();
}
