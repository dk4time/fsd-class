package com.fsd.approvalworkflow.security.jwt;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.security.CurrentUser;
import com.fsd.approvalworkflow.security.SecurityErrorWriter;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs once per HTTP request, BEFORE any controller:
 *
 *   1. find a token: "Authorization: Bearer ..." header, else the access_token cookie
 *   2. verify signature + expiry                       (fails -> stay anonymous)
 *   3. not logged out? (revoked_tokens)                (fails -> stay anonymous)
 *   4. load the user from MongoDB: exists and active?  (fails -> stay anonymous)
 *   5. put the user into the SecurityContext with authority ROLE_<role> from the DATABASE
 *
 * It never sends a 401 itself. It just leaves the request anonymous and notes the reason;
 * Spring Security then rejects anonymous access to protected URLs through
 * RestAuthenticationEntryPoint, which reads that reason.
 *
 * Not a @Component on purpose: Spring Boot would also register it as a normal servlet
 * filter, and it would run twice. SecurityConfig creates it.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Request attribute with the reason authentication failed, shown in the 401 message. */
    public static final String AUTH_ERROR = "auth.error";

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;
    private final RevokedTokenRepository revokedTokens;
    private final UserRepository users;
    private final AuthCookies cookies;
    private final SecurityErrorWriter errorWriter;

    public JwtAuthenticationFilter(JwtService jwtService, RevokedTokenRepository revokedTokens, UserRepository users,
                                   AuthCookies cookies, SecurityErrorWriter errorWriter) {
        this.jwtService = jwtService;
        this.revokedTokens = revokedTokens;
        this.users = users;
        this.cookies = cookies;
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            try {
                authenticate(token, request);
            } catch (ExpiredJwtException e) {
                request.setAttribute(AUTH_ERROR, "Your session has expired. Please log in again.");
            } catch (JwtException | IllegalArgumentException e) {
                log.debug("Rejected token: {}", e.getMessage());
                request.setAttribute(AUTH_ERROR, "Invalid token.");
            } catch (DataAccessException e) {
                // MongoDB down: answer here, because exceptions in filters never reach @RestControllerAdvice
                errorWriter.write(request, response, ErrorCode.DATABASE_UNAVAILABLE, ErrorCode.DATABASE_UNAVAILABLE.defaultMessage());
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token, HttpServletRequest request) {
        VerifiedToken verified = jwtService.verify(token);

        if (revokedTokens.existsByJti(verified.jti())) {
            request.setAttribute(AUTH_ERROR, "You have logged out. Please log in again.");
            return;
        }

        Optional<User> user = users.findById(verified.userId());
        if (user.isEmpty() || !user.get().isActive()) {
            request.setAttribute(AUTH_ERROR, "This account is inactive or no longer exists.");
            return;
        }

        // Role from the database, not from the token: a role change or deactivation takes effect at once.
        CurrentUser me = user.get().toCurrentUser();
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                me, null, List.of(new SimpleGrantedAuthority("ROLE_" + me.role().name())));
        authentication.setDetails(verified); // logout needs the jti and expiry
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (cookies.name().equals(c.getName()) && !c.getValue().isBlank()) {
                    return c.getValue();
                }
            }
        }
        return null;
    }
}
