package com.fsd.approvalworkflow.user.repository;

import java.util.Optional;

import com.fsd.approvalworkflow.user.model.User;

import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Stage 3 had an interface with save, findById, findAll, deleteById and count, and a class
 * that implemented it with a map. Now Spring Data writes the implementation:
 *
 *   MongoRepository        gives save, findById, findAll, deleteById, count, existsById, ...
 *   findByEmail            a "derived query": Spring reads the method name and runs
 *                          db.users.findOne({ email: ? })
 *   UserSearchRepository   our own methods that need MongoTemplate (dynamic filters, aggregation)
 *
 * UserService did not need to change for any of this.
 */
public interface UserRepository extends MongoRepository<User, String>, UserSearchRepository {

    Optional<User> findByEmail(String email);
}
