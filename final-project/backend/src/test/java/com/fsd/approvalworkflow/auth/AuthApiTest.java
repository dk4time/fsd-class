package com.fsd.approvalworkflow.auth;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import com.fsd.approvalworkflow.common.database.DatabaseInitializer;
import com.fsd.approvalworkflow.support.TestAuth;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

/** Register, login, tokens, cookies, logout and the 401/403 responses. */
@SpringBootTest
class AuthApiTest {

    private static final String ASHA = "asha@approvalflow.test";
    private static final String DIVYA = "divya@approvalflow.test";
    private static final String DIVYA_ID = "6744b0a1f1a2b3c4d5e6f006";

    @Autowired private WebApplicationContext ctx;
    @Autowired private DatabaseInitializer database;
    @Autowired private UserRepository users;
    @Value("${app.jwt.secret}") private String secret;

    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();
        mvc = TestAuth.anonymous(ctx);
    }

    private String json(String email, String password) {
        return "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}";
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    // ------------------------------------------------------------------ register

    @Test
    void registerCreatesAUserAndIgnoresARequestedRole() throws Exception {
        String body = """
                {"name": "Lakshmi Rao", "email": "  Lakshmi@ApprovalFlow.test ", "password": "Secret123", "role": "ADMIN"}
                """;
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("lakshmi@approvalflow.test"))
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json("LAKSHMI@approvalflow.test", "Secret123")))
                .andExpect(status().isOk());
    }

    @Test
    void registerRejectsTakenEmailInAnyCase() throws Exception {
        String body = """
                {"name": "Asha Again", "email": "ASHA@approvalflow.test", "password": "Secret123"}
                """;
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));
    }

    @Test
    void registerRejectsWeakPasswordAndBadEmail() throws Exception {
        String body = """
                {"name": "Weak", "email": "not-an-email", "password": "password"}
                """;
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"))
                .andExpect(jsonPath("$.errors[1].field").value("password"));
    }

    // ------------------------------------------------------------------ login

    @Test
    void loginReturnsTokenAndSetsHttpOnlyCookie() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(ASHA, TestAuth.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.name").value("Asha Nair"))
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(jsonPath("$.data.expiresAt").isString())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        allOf(containsString("access_token="), containsString("HttpOnly"), containsString("SameSite=Lax"), containsString("Path=/"))));
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(ASHA, "WrongPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json("nobody@approvalflow.test", "WrongPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void inactiveUserCannotLogIn() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json("suresh@approvalflow.test", TestAuth.PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
    }

    // ------------------------------------------------------------------ using the token

    @Test
    void noTokenGets401InTheEnvelope() throws Exception {
        mvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/requests"));
    }

    @Test
    void bearerHeaderOrCookieBothWork() throws Exception {
        String token = TestAuth.login(mvc, ASHA);
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(ASHA));
        mvc.perform(get("/api/auth/me").cookie(new Cookie("access_token", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(ASHA));
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        String token = TestAuth.login(mvc, ASHA);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(tampered)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid token."));
    }

    @Test
    void tokenSignedWithAnotherSecretCannotClaimAdmin() throws Exception {
        String forged = Jwts.builder().subject(DIVYA_ID).id("forged").issuer("approval-workflow-api")
                .claim("role", "ADMIN").expiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor("an-attacker-guessed-this-secret-0123456789".getBytes(StandardCharsets.UTF_8)))
                .compact();
        mvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(forged)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejectedWithAClearMessage() throws Exception {
        String expired = Jwts.builder().subject(DIVYA_ID).id("old").issuer("approval-workflow-api")
                .issuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .expiration(Date.from(Instant.now().minusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Your session has expired. Please log in again."));
    }

    // ------------------------------------------------------------------ logout, deactivation, role changes

    @Test
    void logoutBlocksTheTokenAndClearsTheCookie() throws Exception {
        String token = TestAuth.login(mvc, ASHA);
        mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("You have logged out. Please log in again."));
    }

    @Test
    void deactivatingAUserStopsTheirExistingToken() throws Exception {
        String token = TestAuth.login(mvc, DIVYA);
        User divya = users.findById(DIVYA_ID).orElseThrow();
        divya.setActive(false);
        users.save(divya);
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void roleComesFromTheDatabaseNotFromTheToken() throws Exception {
        String token = TestAuth.login(mvc, DIVYA); // token says USER
        User divya = users.findById(DIVYA_ID).orElseThrow();
        divya.setRole(Role.REVIEWER);              // ADMIN changes her role afterwards
        users.save(divya);
        String body = """
                {"title": "Should be refused", "description": "Divya is a reviewer now.", "category": "IT", "priority": "LOW"}
                """;
        mvc.perform(post("/api/requests").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ACTION"));
    }

    // ------------------------------------------------------------------ admin area

    @Test
    void adminAreaIsForAdminsOnly() throws Exception {
        String userToken = TestAuth.login(mvc, ASHA);
        mvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(userToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ACTION"));

        String adminToken = TestAuth.login(mvc, "admin@approvalflow.test");
        mvc.perform(get("/api/admin/users").param("role", "REVIEWER").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].name").value("Meena Iyer"))
                .andExpect(jsonPath("$.data.content[0].passwordHash").doesNotExist());
        mvc.perform(get("/api/admin/users").param("sort", "passwordHash,asc").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
    }

    @Test
    void swaggerStaysPublic() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
        mvc.perform(get("/v3/api-docs")).andExpect(jsonPath("$.paths['/api/auth/login'].post.security", not(org.hamcrest.Matchers.nullValue())));
    }
}
