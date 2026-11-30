package com.fsd.approvalworkflow.user;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end tests of the HTTP API against the seeded in-memory users.
 * Stage 8 explains testing in depth; here they prove the envelope, the validation
 * and every error path work. Each test uses its own email, so the tests do not depend on each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UserApiTest {

    private static final String PRIYA_ID = "6744b0a1f1a2b3c4d5e6f001";   // ADMIN
    private static final String ASHA_EMAIL = "asha@approvalflow.test";

    @Autowired
    private MockMvc mvc;

    private static String body(String name, String email, String role) {
        return """
                {"name": "%s", "email": "%s", "role": "%s"}
                """.formatted(name, email, role);
    }

    private static String uniqueEmail() {
        return "u" + UUID.randomUUID().toString().substring(0, 8) + "@approvalflow.test";
    }

    private String createUser(String email) throws Exception {
        String json = mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("Test User", email, "USER")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.id");
    }

    // ------------------------------------------------------------------ create

    @Test
    void createReturns201AndIgnoresServerOwnedFields() throws Exception {
        String email = uniqueEmail();
        String json = """
                {"name": "  Lakshmi Rao  ", "email": "%s", "role": "REVIEWER",
                 "id": "ffffffffffffffffffffffff", "createdAt": "2000-01-01T00:00:00Z"}
                """.formatted(email.toUpperCase());
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.message").value("User created"))
                .andExpect(jsonPath("$.path").value("/api/users"))
                .andExpect(jsonPath("$.data.id", matchesPattern("^[0-9a-f]{24}$")))
                .andExpect(jsonPath("$.data.id", not(is("ffffffffffffffffffffffff"))))
                .andExpect(jsonPath("$.data.name").value("Lakshmi Rao"))     // trimmed
                .andExpect(jsonPath("$.data.email").value(email))             // lower-cased
                .andExpect(jsonPath("$.data.role").value("REVIEWER"))
                .andExpect(jsonPath("$.data.active").value(true))             // default
                .andExpect(jsonPath("$.data.createdAt", not(is("2000-01-01T00:00:00Z"))));
    }

    @Test
    void createWithInvalidFieldsReturnsEveryFieldError() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("A", "not-an-email", "MANAGER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[*].field").value(contains("email", "name", "role")))
                .andExpect(jsonPath("$.errors[2].message").value("must be one of USER, REVIEWER, ADMIN"));
    }

    @Test
    void duplicateEmailReturns409EvenWithDifferentCase() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("Asha Again", "ASHA@ApprovalFlow.test", "USER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"))
                .andExpect(jsonPath("$.message").value("Email " + ASHA_EMAIL + " is already registered"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content("{ \"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void wrongContentTypeReturns415() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    // ------------------------------------------------------------------ list / get

    @Test
    void listFiltersByRoleAndActive() throws Exception {
        mvc.perform(get("/api/users").param("role", "REVIEWER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].role", everyItem(is("REVIEWER"))))
                .andExpect(jsonPath("$.data[*].name", hasItem("Meena Iyer")));
        mvc.perform(get("/api/users").param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].active", everyItem(is(false))))
                .andExpect(jsonPath("$.data[*].name", hasItem("Suresh Babu")));
    }

    @Test
    void listWithUnknownRoleReturns400() throws Exception {
        mvc.perform(get("/api/users").param("role", "MANAGER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("role"));
    }

    @Test
    void getReturnsTheSeededAdmin() throws Exception {
        mvc.perform(get("/api/users/{id}", PRIYA_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Priya Sharma"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
    }

    @Test
    void getUnknownIdReturns404AndBadIdReturns400() throws Exception {
        mvc.perform(get("/api/users/{id}", "aaaaaaaaaaaaaaaaaaaaaaaa"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/users/{id}", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }

    // ------------------------------------------------------------------ update / delete

    @Test
    void updateChangesFieldsAndKeepsActiveWhenMissing() throws Exception {
        String email = uniqueEmail();
        String id = createUser(email);
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body("Promoted User", email, "REVIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User updated"))
                .andExpect(jsonPath("$.data.name").value("Promoted User"))
                .andExpect(jsonPath("$.data.role").value("REVIEWER"))
                .andExpect(jsonPath("$.data.active").value(true));
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Promoted User\", \"email\": \"%s\", \"role\": \"REVIEWER\", \"active\": false}".formatted(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    void updateToSomeoneElsesEmailReturns409() throws Exception {
        String id = createUser(uniqueEmail());
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body("Test User", ASHA_EMAIL, "USER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));
    }

    @Test
    void updateUnknownIdReturns404() throws Exception {
        mvc.perform(put("/api/users/{id}", "aaaaaaaaaaaaaaaaaaaaaaaa").contentType(MediaType.APPLICATION_JSON).content(body("Nobody", uniqueEmail(), "USER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateWithInvalidBodyListsEachField() throws Exception {
        String id = createUser(uniqueEmail());
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"A\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(contains("email", "name", "role")));
    }

    @Test
    void deleteRemovesTheUser() throws Exception {
        String id = createUser(uniqueEmail());
        mvc.perform(delete("/api/users/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User deleted"))
                .andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(get("/api/users/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/users/{id}", id)).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ framework errors use the envelope too

    @Test
    void unknownEndpointAndWrongMethodUseTheEnvelope() throws Exception {
        mvc.perform(get("/api/usres"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(patch("/api/users"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }
}
