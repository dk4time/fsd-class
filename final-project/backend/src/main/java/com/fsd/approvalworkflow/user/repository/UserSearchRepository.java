package com.fsd.approvalworkflow.user.repository;

import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserSearchRepository {

    /** All filters optional. q matches part of the name or email, any case. */
    Page<User> search(Role role, Boolean active, String q, Pageable pageable);
}
