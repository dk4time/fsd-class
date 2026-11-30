package com.fsd.approvalworkflow.security.jwt;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface RevokedTokenRepository extends MongoRepository<RevokedToken, String> {

    /** Runs on every authenticated request; served by the unique index uk_revoked_jti. */
    boolean existsByJti(String jti);
}
