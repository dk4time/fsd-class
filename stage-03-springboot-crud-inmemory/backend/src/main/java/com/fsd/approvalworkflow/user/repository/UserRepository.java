package com.fsd.approvalworkflow.user.repository;

import java.util.List;
import java.util.Optional;

import com.fsd.approvalworkflow.user.model.User;

/**
 * Storage for users. The method names match Spring Data on purpose: in Stage 4 this becomes
 *
 *     public interface UserRepository extends MongoRepository&lt;User, String&gt; {
 *         Optional&lt;User&gt; findByEmail(String email);
 *     }
 *
 * and UserService keeps working without changes.
 */
public interface UserRepository {

    /** Insert when id is null, otherwise replace. Returns the saved copy (with its id). */
    User save(User user);

    Optional<User> findById(String id);

    Optional<User> findByEmail(String email);

    List<User> findAll();

    void deleteById(String id);

    long count();
}
