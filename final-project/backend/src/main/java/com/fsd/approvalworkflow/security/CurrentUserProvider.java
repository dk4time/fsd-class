package com.fsd.approvalworkflow.security;

/**
 * "Who is calling?" Services depend on this interface, not on how the answer is found.
 *
 *   Stage 3-4: DemoCurrentUserProvider      -> a fixed user from application.yml (deleted now)
 *   Stage 5+:  SecurityCurrentUserProvider  -> the user the JWT filter put into the SecurityContext
 *
 * Swapping the implementation does not change a single line of the services.
 */
public interface CurrentUserProvider {

    CurrentUser get();
}
