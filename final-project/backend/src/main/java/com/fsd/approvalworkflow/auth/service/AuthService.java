package com.fsd.approvalworkflow.auth.service;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

import com.fsd.approvalworkflow.auth.dto.LoginRequest;
import com.fsd.approvalworkflow.auth.dto.LoginResponse;
import com.fsd.approvalworkflow.auth.dto.RegisterRequest;
import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.service.AuditService;
import java.util.Map;
import com.fsd.approvalworkflow.common.exception.ApiException;
import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ForbiddenException;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.security.CurrentUserProvider;
import com.fsd.approvalworkflow.security.jwt.IssuedToken;
import com.fsd.approvalworkflow.security.jwt.JwtService;
import com.fsd.approvalworkflow.security.jwt.RevokedToken;
import com.fsd.approvalworkflow.security.jwt.RevokedTokenRepository;
import com.fsd.approvalworkflow.security.jwt.VerifiedToken;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository users;
    private final RevokedTokenRepository revokedTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CurrentUserProvider currentUser;
    private final MongoTemplate mongo;
    private final Clock clock;
    private final AuditService audit;

    /** Compared against when the email is unknown, so "no such user" takes as long as "wrong password". */
    private final String dummyHash;

    public AuthService(UserRepository users, RevokedTokenRepository revokedTokens, PasswordEncoder passwordEncoder,
                       JwtService jwtService, CurrentUserProvider currentUser, MongoTemplate mongo, Clock clock,
                       AuditService audit) {
        this.users = users;
        this.revokedTokens = revokedTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.currentUser = currentUser;
        this.mongo = mongo;
        this.clock = clock;
        this.audit = audit;
        this.dummyHash = passwordEncoder.encode("not-a-real-password-1");
    }

    // ---------------------------------------------------------------- register (FR-AUTH-01)
    public UserResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "An account with this email already exists");
        }
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password())); // never store the plain password
        user.setRole(Role.USER);                                          // never from the request
        user.setActive(true);
        user.setActiveRequestCount(0);
        try {
            User saved = users.save(user);
            audit.record(AuditAction.USER_REGISTERED, saved.toCurrentUser(), AuditEntity.USER, saved.getId(), Map.of("email", email, "role", "USER"));
            return UserResponse.from(saved);
        } catch (DuplicateKeyException e) {
            // Two registrations with the same email at the same moment: the unique index stops the second.
            throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "An account with this email already exists");
        }
    }

    // ---------------------------------------------------------------- login (FR-AUTH-02)
    public LoginResult login(LoginRequest request) {
        Optional<User> found = users.findByEmail(normalize(request.email()));

        // Same message for "unknown email" and "wrong password": the API must not reveal which emails exist.
        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordOk = passwordEncoder.matches(request.password(), hash);
        if (found.isEmpty() || !passwordOk) {
            audit.anonymous(AuditAction.LOGIN_FAILED, normalize(request.email()), AuditEntity.AUTH,
                    found.map(User::getId).orElse(null), Map.of("reason", "BAD_CREDENTIALS"));
            throw new ApiException(ErrorCode.BAD_CREDENTIALS, "Invalid email or password");
        }
        User user = found.get();
        if (!user.isActive()) { // checked only after the password is right
            audit.anonymous(AuditAction.LOGIN_FAILED, user.getEmail(), AuditEntity.AUTH, user.getId(), Map.of("reason", "ACCOUNT_INACTIVE"));
            throw new ForbiddenException(ErrorCode.ACCOUNT_INACTIVE, "This account is inactive. Contact an administrator.");
        }

        // Partial update: only lastLoginAt. save() would rewrite the whole user and bump its version.
        mongo.updateFirst(query(where("_id").is(user.getId())), new Update().set("lastLoginAt", clock.instant()), User.class);

        IssuedToken token = jwtService.issue(user);
        audit.record(AuditAction.LOGIN_SUCCESS, user.toCurrentUser(), AuditEntity.AUTH, user.getId(), Map.of());
        return new LoginResult(new LoginResponse(UserResponse.from(user), token.token(), token.expiresAt()), token);
    }

    /** The response body plus the token details the controller needs for the cookie. */
    public record LoginResult(LoginResponse body, IssuedToken token) {
    }

    // ---------------------------------------------------------------- logout (FR-AUTH-04)
    public void logout(VerifiedToken token) {
        if (!revokedTokens.existsByJti(token.jti())) {
            revokedTokens.save(new RevokedToken(null, token.jti(), token.userId(), clock.instant(), token.expiresAt()));
            audit.record(AuditAction.LOGOUT, currentUser.get(), AuditEntity.AUTH, token.userId(), Map.of());
        }
    }

    // ---------------------------------------------------------------- me
    public UserResponse me() {
        String id = currentUser.get().id();
        return users.findById(id).map(UserResponse::from).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
