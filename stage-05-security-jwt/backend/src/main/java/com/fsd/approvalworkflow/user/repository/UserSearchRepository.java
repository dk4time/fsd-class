package com.fsd.approvalworkflow.user.repository;

import java.util.List;

import com.fsd.approvalworkflow.user.dto.RoleCount;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Queries a method name cannot express. Spring Data finds the class named
 * UserSearchRepositoryImpl and plugs its methods into UserRepository.
 */
public interface UserSearchRepository {

    /** Optional filters + one page, sorted as the Pageable says. */
    Page<User> search(UserFilter filter, Pageable pageable);

    /** Users per role, with how many are active (an aggregation pipeline). */
    List<RoleCount> countByRole();
}
