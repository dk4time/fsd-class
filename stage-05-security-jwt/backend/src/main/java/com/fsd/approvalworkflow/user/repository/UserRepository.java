package com.fsd.approvalworkflow.user.repository;

import java.util.Optional;

import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.data.mongodb.repository.MongoRepository;

/** Stage 4's repository plus two derived queries that login and AdminBootstrap need. */
public interface UserRepository extends MongoRepository<User, String>, UserSearchRepository {

    /** Callers must pass the email already lowercased. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);
}
