package com.fsd.approvalworkflow.security.jwt;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Builds the Set-Cookie header that carries the JWT to the browser (FR-AUTH-03).
 *
 *   HttpOnly  JavaScript cannot read it, so an XSS bug cannot steal the token
 *   Secure    only sent over HTTPS (switched off for http://localhost in development)
 *   SameSite  Lax: not sent on cross-site POST/PUT/DELETE, which blocks CSRF
 *   Path=/    sent with every request to this server
 *   Max-Age   the browser forgets it when the token expires
 */
@Component
public class AuthCookies {

    private final JwtProperties props;

    public AuthCookies(JwtProperties props) {
        this.props = props;
    }

    public String name() {
        return props.cookie().name();
    }

    public ResponseCookie withToken(String token, Duration maxAge) {
        return base(token).maxAge(maxAge).build();
    }

    /** Same cookie, empty, Max-Age=0: the browser deletes it. */
    public ResponseCookie cleared() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(props.cookie().name(), value)
                .httpOnly(true)
                .secure(props.cookie().secure())
                .sameSite(props.cookie().sameSite())
                .path("/");
    }
}
