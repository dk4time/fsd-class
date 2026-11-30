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
 * End-to-end tests of the HTTP API against MongoDB (database approval_workflow_stage4_test,
 * reloaded with the 7 sample users when the test context starts). The first 15 tests are the
 * Stage 3 tests, unchanged except for the paged list: the API behaves the same on MongoDB.
 * Each test uses its own email, so the tests do not depend on each other.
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
                .andExpect(jsonPath("$.data.content[*].role", everyItem(is("REVIEWER"))))
                .andExpect(jsonPath("$.data.content[*].name", hasItem("Meena Iyer")));
        mvc.perform(get("/api/users").param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].active", everyItem(is(false))))
                .andExpect(jsonPath("$.data.content[*].name", hasItem("Suresh Babu")));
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

    // ------------------------------------------------------------------ new in Stage 4: paging, search, sort, stats

    @Test
    void listIsPagedAndSortedByNameByDefault() throws Exception {
        mvc.perform(get("/api/users").param("role", "USER").param("active", "true").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.content[*].name").value(contains("Asha Nair", "Divya Menon")))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.first").value(true))
                .andExpect(jsonPath("$.data.sort").value("name,asc"));
    }

    @Test
    void secondPageContinuesWhereTheFirstStopped() throws Exception {
        mvc.perform(get("/api/users").param("role", "REVIEWER").param("size", "1").param("page", "1").param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].name").value("Ravi Kumar"))
                .andExpect(jsonPath("$.data.totalPages").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
    }

    @Test
    void searchMatchesNameOrEmailIgnoringCase() throws Exception {
        mvc.perform(get("/api/users").param("q", "MEENA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("meena.reviewer@approvalflow.test"));
        mvc.perform(get("/api/users").param("q", "reviewer@"))
                .andExpect(jsonPath("$.data.content[*].name", hasItem("Ravi Kumar")));
        mvc.perform(get("/api/users").param("q", ".*"))          // taken literally, not as a regex
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    void sortDescendingAndUnknownSortField() throws Exception {
        mvc.perform(get("/api/users").param("role", "REVIEWER").param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].name").value("Ravi Kumar"));
        mvc.perform(get("/api/users").param("sort", "passwordHash"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
    }

    @Test
    void statsCountUsersPerRole() throws Exception {
        mvc.perform(get("/api/users/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].role").value(contains("ADMIN", "REVIEWER", "USER")))
                .andExpect(jsonPath("$.data[0].total").value(1))
                .andExpect(jsonPath("$.data[0].active").value(1));
    }
}
