package com.fsd.approvalworkflow.security;

import com.fsd.approvalworkflow.common.exception.ApiException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The Stage 5 answer to "who is calling?": the user JwtAuthenticationFilter put into the
 * SecurityContext after verifying the token. It replaces DemoCurrentUserProvider from
 * Stages 3-4, and no service had to change.
 */
@Component
public class SecurityCurrentUserProvider implements CurrentUserProvider {

    @Override
    public CurrentUser get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CurrentUser user) {
            return user;
        }
        // Only reachable if a protected service is called without the security filter (a bug)
        throw new ApiException(ErrorCode.UNAUTHORIZED, "Please log in to use this API.");
    }
}
