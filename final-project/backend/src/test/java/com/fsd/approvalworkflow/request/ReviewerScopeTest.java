package com.fsd.approvalworkflow.request;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fsd.approvalworkflow.common.database.DatabaseInitializer;
import com.fsd.approvalworkflow.support.TestAuth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

/** Same API, logged in as Ravi Kumar (REVIEWER). */
@SpringBootTest
class ReviewerScopeTest {

    private static final String RAVI_ID = "6744b0a1f1a2b3c4d5e6f002";
    private static final String MEENAS_REQUEST = "6744c0a1f1a2b3c4d5e6f709"; // REQ-2026-000009, assigned to Meena

    @Autowired
    private WebApplicationContext ctx;

    @Autowired
    private DatabaseInitializer database;

    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();                       // every test starts from the sample data
        mvc = TestAuth.as(ctx, "ravi.reviewer@approvalflow.test");    // logs in for real, sends the Bearer token
    }

    @Test
    void reviewerSeesOnlyAssignedRequests() throws Exception {
        mvc.perform(get("/api/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].assignedReviewer.userId", everyItem(is(RAVI_ID))));
    }

    @Test
    void reviewerCannotCreate() throws Exception {
        String body = """
                {"title": "Reviewer request", "description": "Reviewers do not create requests.",
                 "category": "IT", "priority": "LOW"}
                """;
        mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ACTION"));
    }

    @Test
    void reviewerCannotOpenAnotherReviewersRequest() throws Exception {
        mvc.perform(get("/api/requests/{id}", MEENAS_REQUEST))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ASSIGNED"));
    }
}
