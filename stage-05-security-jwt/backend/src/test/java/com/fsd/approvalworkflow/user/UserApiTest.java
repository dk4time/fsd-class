package com.fsd.approvalworkflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fsd.approvalworkflow.common.database.DatabaseInitializer;
import com.fsd.approvalworkflow.support.TestAuth;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

/**
 * The Stage 4 user API behind login. Each test names the layer that answers:
 *   URL rule (SecurityConfig)       "...access this resource."
 *   @PreAuthorize (UserController)  "...perform this action"
 *   service check (UserService)     NOT_OWNER, SELF_MODIFICATION
 */
@SpringBootTest
class UserApiTest {

    private static final String ADMIN = "admin@approvalflow.test";
    private static final String PRIYA_ID = "6744b0a1f1a2b3c4d5e6f001";
    private static final String ASHA = "asha@approvalflow.test";
    private static final String ASHA_ID = "6744b0a1f1a2b3c4d5e6f004";
    private static final String KARTHIK_ID = "6744b0a1f1a2b3c4d5e6f005";
    private static final String SURESH_ID = "6744b0a1f1a2b3c4d5e6f007";

    @Autowired private WebApplicationContext ctx;
    @Autowired private DatabaseInitializer database;
    @Autowired private UserRepository users;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();
    }

    private static String body(String name, String email, String role, String password) {
        return """
                {"name": "%s", "email": "%s", "role": "%s"%s}
                """.formatted(name, email, role, password == null ? "" : ", \"password\": \"" + password + "\"");
    }

    // ------------------------------------------------------------------ who may call what

    @Test
    void notLoggedInGets401() throws Exception {
        TestAuth.anonymous(ctx).perform(get("/api/users/{id}", ASHA_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void userCannotListUsers_preAuthorizeLayer() throws Exception {
        TestAuth.as(ctx, ASHA).perform(get("/api/users"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ACTION"))
                .andExpect(jsonPath("$.message").value("Your role is not allowed to perform this action"));
    }

    @Test
    void userCannotSeeStats_urlLayer() throws Exception {
        TestAuth.as(ctx, ASHA).perform(get("/api/users/stats"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Your role is not allowed to access this resource."));
    }

    @Test
    void userCanReadOnlyTheirOwnAccount_serviceLayer() throws Exception {
        MockMvc asha = TestAuth.as(ctx, ASHA);
        asha.perform(get("/api/users/{id}", ASHA_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(ASHA))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
        asha.perform(get("/api/users/{id}", KARTHIK_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_OWNER"));
    }

    @Test
    void userCannotCreateOrDelete() throws Exception {
        MockMvc asha = TestAuth.as(ctx, ASHA);
        asha.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("Sneaky Admin", "sneaky@approvalflow.test", "ADMIN", "Secret123")))
                .andExpect(status().isForbidden());
        asha.perform(delete("/api/users/{id}", KARTHIK_ID))
                .andExpect(status().isForbidden());
        assertThat(users.existsByEmail("sneaky@approvalflow.test")).isFalse();
    }

    // ------------------------------------------------------------------ ADMIN: the Stage 4 API

    @Test
    void adminListsSearchesAndSortsWithoutHashes() throws Exception {
        MockMvc admin = TestAuth.as(ctx, ADMIN);
        admin.perform(get("/api/users").param("role", "REVIEWER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[*].name").value(contains("Meena Iyer", "Ravi Kumar")))
                .andExpect(jsonPath("$.data.content[0].passwordHash").doesNotExist());
        admin.perform(get("/api/users").param("sort", "passwordHash,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
        admin.perform(get("/api/users/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].role").value("ADMIN"))
                .andExpect(jsonPath("$.data[0].total").value(1));
    }

    @Test
    void adminCreatesAReviewerWhoCanLogIn() throws Exception {
        TestAuth.as(ctx, ADMIN).perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content(body("Arjun Das", "Arjun.Reviewer@approvalflow.test", "REVIEWER", "Welcome123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("REVIEWER"))
                .andExpect(jsonPath("$.data.email").value("arjun.reviewer@approvalflow.test"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist());

        assertThat(users.findByEmail("arjun.reviewer@approvalflow.test").orElseThrow().getPasswordHash()).startsWith("$2a$10$");

        TestAuth.anonymous(ctx).perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"arjun.reviewer@approvalflow.test\", \"password\": \"Welcome123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("REVIEWER"));
    }

    @Test
    void createNeedsAPasswordAndAFreeEmail() throws Exception {
        MockMvc admin = TestAuth.as(ctx, ADMIN);
        admin.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("No Password", "nopass@approvalflow.test", "USER", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
        admin.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("Weak", "weak@approvalflow.test", "USER", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
        admin.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("Asha Again", "ASHA@approvalflow.test", "USER", "Secret123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));
    }

    @Test
    void adminResetsAPasswordWithPut() throws Exception {
        TestAuth.as(ctx, ADMIN).perform(put("/api/users/{id}", KARTHIK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Karthik Raj", "karthik@approvalflow.test", "USER", "NewPass456")))
                .andExpect(status().isOk());
        MockMvc anon = TestAuth.anonymous(ctx);
        anon.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"karthik@approvalflow.test\", \"password\": \"Password@123\"}"))
                .andExpect(status().isUnauthorized());
        anon.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"karthik@approvalflow.test\", \"password\": \"NewPass456\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void adminCannotDemoteDeactivateOrDeleteThemselves() throws Exception {
        MockMvc admin = TestAuth.as(ctx, ADMIN);
        admin.perform(put("/api/users/{id}", PRIYA_ID).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Priya Sharma", ADMIN, "USER", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SELF_MODIFICATION"));
        admin.perform(put("/api/users/{id}", PRIYA_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Priya Sharma\", \"email\": \"" + ADMIN + "\", \"role\": \"ADMIN\", \"active\": false}"))
                .andExpect(status().isConflict());
        admin.perform(delete("/api/users/{id}", PRIYA_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SELF_MODIFICATION"));
        admin.perform(put("/api/users/{id}", PRIYA_ID).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Priya S. Sharma", ADMIN, "ADMIN", null)))
                .andExpect(status().isOk());   // changing your own name is fine
    }

    @Test
    void adminDeletesAnotherUser() throws Exception {
        MockMvc admin = TestAuth.as(ctx, ADMIN);
        admin.perform(delete("/api/users/{id}", SURESH_ID)).andExpect(status().isOk());
        admin.perform(get("/api/users/{id}", SURESH_ID)).andExpect(status().isNotFound());
    }
}
