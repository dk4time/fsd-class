package com.fsd.approvalworkflow.request;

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

import com.jayway.jsonpath.JsonPath;

import com.fsd.approvalworkflow.common.database.DatabaseInitializer;
import com.fsd.approvalworkflow.support.TestAuth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

/**
 * End-to-end tests of the HTTP API, logged in as Asha Nair (USER).
 * They run against MongoDB (database approval_workflow_test, reloaded before every test;
 * see src/test/resources/config/application.yml). Stage 8 explains testing in depth;
 * here they prove the envelope, the validation and every error path work.
 */
@SpringBootTest
class RequestApiTest {

    private static final String ASHA_ID = "6744b0a1f1a2b3c4d5e6f004";
    private static final String ARCHIVED_ID = "6744c0a1f1a2b3c4d5e6f701";   // REQ-2026-000001, Asha, CLOSED + archived
    private static final String REJECTED_ID = "6744c0a1f1a2b3c4d5e6f702";   // REQ-2026-000002, Asha, REJECTED
    private static final String KARTHIKS_ID = "6744c0a1f1a2b3c4d5e6f705";   // REQ-2026-000005, Karthik
    private static final String VALID_BODY = """
            {"title": "Projector for training room",
             "description": "Ceiling projector for the 30-seat training room.",
             "category": "GENERAL", "priority": "LOW"}
            """;

    @Autowired
    private WebApplicationContext ctx;

    @Autowired
    private DatabaseInitializer database;

    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();                       // every test starts from the sample data
        mvc = TestAuth.as(ctx, "asha@approvalflow.test");    // logs in for real, sends the Bearer token
    }

    private String createDraft() throws Exception {
        String json = mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.id");
    }

    // ------------------------------------------------------------------ create

    @Test
    void createReturns201AndIgnoresServerOwnedFields() throws Exception {
        String body = """
                {"title": "Projector for training room",
                 "description": "Ceiling projector for the 30-seat training room.",
                 "category": "GENERAL", "priority": "LOW",
                 "status": "APPROVED", "createdBy": {"userId": "someone-else", "name": "Hacker"}, "version": 99}
                """;
        mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.path").value("/api/requests"))
                .andExpect(jsonPath("$.data.id", matchesPattern("^[0-9a-f]{24}$")))
                .andExpect(jsonPath("$.data.requestNo", matchesPattern("^REQ-\\d{4}-\\d{6}$")))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.createdBy.userId").value(ASHA_ID))
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.data.history[0].action").value("CREATED"));
    }

    @Test
    void createWithInvalidFieldsReturnsEveryFieldError() throws Exception {
        String body = """
                {"title": "Hi", "category": "it", "priority": "URGENT"}
                """;
        mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(4))
                .andExpect(jsonPath("$.errors[*].field").value(org.hamcrest.Matchers.contains("category", "description", "priority", "title")))
                .andExpect(jsonPath("$.errors[2].message").value("must be one of LOW, MEDIUM, HIGH, CRITICAL"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON).content("{ \"title\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void wrongContentTypeReturns415() throws Exception {
        mvc.perform(post("/api/requests").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    // ------------------------------------------------------------------ list / get

    @Test
    void listShowsOnlyMyRequests() throws Exception {
        mvc.perform(get("/api/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].createdBy.userId", everyItem(is(ASHA_ID))))
                .andExpect(jsonPath("$.data.content[*].id", not(hasItem(KARTHIKS_ID))));
    }

    @Test
    void listWithUnknownStatusReturns400() throws Exception {
        mvc.perform(get("/api/requests").param("status", "WAITING"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("status[0]"));
    }

    @Test
    void getUnknownIdReturns404AndBadIdReturns400() throws Exception {
        mvc.perform(get("/api/requests/{id}", "aaaaaaaaaaaaaaaaaaaaaaaa"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/requests/{id}", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }

    @Test
    void someoneElsesRequestReturns403() throws Exception {
        mvc.perform(get("/api/requests/{id}", KARTHIKS_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_OWNER"));
    }

    // ------------------------------------------------------------------ update / delete

    @Test
    void updateDraftChangesFieldsAndVersion() throws Exception {
        String id = createDraft();
        String body = """
                {"title": "Two projectors for training rooms",
                 "description": "Ceiling projectors for both training rooms.",
                 "category": "GENERAL", "priority": "MEDIUM"}
                """;
        mvc.perform(put("/api/requests/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Two projectors for training rooms"))
                .andExpect(jsonPath("$.data.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    void updateOutsideDraftReturns409() throws Exception {
        mvc.perform(put("/api/requests/{id}", REJECTED_ID).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_EDITABLE"));
        mvc.perform(put("/api/requests/{id}", ARCHIVED_ID).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REQUEST_ARCHIVED"));
    }

    @Test
    void deleteIsSoftAndHidesTheRequest() throws Exception {
        String id = createDraft();
        mvc.perform(delete("/api/requests/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request deleted"));
        mvc.perform(get("/api/requests/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/requests")).andExpect(jsonPath("$.data.content[*].id", not(hasItem(id))));
    }

    @Test
    void updateWithInvalidBodyListsEachField() throws Exception {
        String id = createDraft();
        mvc.perform(put("/api/requests/{id}", id).contentType(MediaType.APPLICATION_JSON).content("{\"title\": \"Hi\", \"priority\": \"URGENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(org.hamcrest.Matchers.contains("category", "description", "priority", "title")));
    }

    // ------------------------------------------------------------------ framework errors use the envelope too

    @Test
    void unknownEndpointAndWrongMethodUseTheEnvelope() throws Exception {
        mvc.perform(get("/api/reqests"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(patch("/api/requests"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }
}
