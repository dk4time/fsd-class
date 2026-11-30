package com.fsd.approvalworkflow.security;

/**
 * "Who is calling?" Services depend on this interface, not on how the answer is found.
 *
 *   Stage 3-4: nobody asked: anyone could call every endpoint
 *   Stage 5+:  SecurityCurrentUserProvider  -> the user the JWT filter put into the SecurityContext
 *
 * UserService asks it "is this your own account?". Tests or later stages can swap the
 * implementation without changing a single line of the services.
 */
public interface CurrentUserProvider {

    CurrentUser get();
}
