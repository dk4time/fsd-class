package com.fsd.approvalworkflow.security.jwt;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import com.fsd.approvalworkflow.user.model.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.springframework.stereotype.Service;

/**
 * Creates and verifies JWTs signed with HMAC-SHA. jjwt picks the strongest algorithm the key
 * allows: a 32-47 byte secret gives HS256, 48-63 bytes HS384, 64+ bytes HS512.
 *
 * A JWT is three Base64URL parts: header.payload.signature. Anyone can READ the payload
 * (paste one into jwt.io), so it holds no secrets. Nobody can CHANGE it without the secret,
 * because the signature would no longer match.
 *
 * Payload we issue:
 *   sub  user id        (who)            jti  random token id   (for logout)
 *   iss  our app name   (who issued it)  iat / exp              (issued at / expires at)
 *   name, email, role   (handy for the frontend to display; the SERVER re-reads the role from the database)
 */
@Service
public class JwtService {

    private final JwtProperties props;
    private final SecretKey key;
    private final Clock clock;

    public JwtService(JwtProperties props, Clock clock) {
        this.props = props;
        String secret = props.secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET is not set. Copy .env.example to .env and generate a secret (see README).");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 characters (256 bits).");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    public IssuedToken issue(User user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(props.expiration());
        String jti = UUID.randomUUID().toString();
        String token = Jwts.builder()
                .subject(user.getId())
                .id(jti)
                .issuer(props.issuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim("name", user.getName())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .signWith(key)
                .compact();
        return new IssuedToken(token, jti, expiresAt);
    }

    /**
     * Checks the signature, the issuer and the expiry (with the server clock).
     * @throws io.jsonwebtoken.ExpiredJwtException if it has expired
     * @throws JwtException if it is malformed, tampered with or from another issuer
     */
    public VerifiedToken verify(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(props.issuer())
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        if (claims.getSubject() == null || claims.getId() == null) {
            throw new JwtException("Token has no subject or id");
        }
        return new VerifiedToken(claims.getSubject(), claims.getId(), claims.getExpiration().toInstant());
    }

    public Duration expiration() {
        return props.expiration();
    }
}
