package com.fsd.approvalworkflow.request;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.oneOf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fsd.approvalworkflow.common.database.DatabaseInitializer;
import com.fsd.approvalworkflow.support.TestAuth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

/**
 * Search, filters, sorting and paging as ADMIN (sees everything), on the 13 sample requests:
 * 1 is soft-deleted (000007) and 1 is archived (000001), so 11 are visible by default.
 * The data is reloaded before every test, so test order does not matter.
 */
@SpringBootTest
class RequestSearchTest {

    @Autowired
    private WebApplicationContext ctx;

    @Autowired
    private DatabaseInitializer database;

    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();                       // every test starts from the sample data
        mvc = TestAuth.as(ctx, "admin@approvalflow.test");    // logs in for real, sends the Bearer token
    }

    @Test
    void defaultPageIsTenNewestFirst() throws Exception {
        mvc.perform(get("/api/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(11))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.content.length()").value(10))
                .andExpect(jsonPath("$.data.first").value(true))
                .andExpect(jsonPath("$.data.sort").value("createdAt,desc"))
                .andExpect(jsonPath("$.data.content[0].requestNo").value("REQ-2026-000010"))
                .andExpect(jsonPath("$.data.content[0].description").doesNotExist());
    }

    @Test
    void secondPageHoldsTheRest() throws Exception {
        mvc.perform(get("/api/requests").param("page", "1"))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.last").value(true));
    }

    @Test
    void sizeIsCappedAt100() throws Exception {
        mvc.perform(get("/api/requests").param("size", "5000"))
                .andExpect(jsonPath("$.data.size").value(100));
    }

    @Test
    void filtersCombineWithAnd() throws Exception {
        mvc.perform(get("/api/requests").param("status", "PENDING,ESCALATED"))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[*].status", everyItem(oneOf("PENDING", "ESCALATED"))));
        mvc.perform(get("/api/requests").param("status", "PENDING,ESCALATED").param("priority", "HIGH,CRITICAL"))
                .andExpect(jsonPath("$.data.totalElements").value(2));
        mvc.perform(get("/api/requests").param("category", "IT").param("from", "2026-11-01").param("to", "2026-11-30"))
                .andExpect(jsonPath("$.data.content[*].requestNo", contains("REQ-2026-000003", "REQ-2026-000005")));
    }

    @Test
    void breachedAndArchivedFlags() throws Exception {
        mvc.perform(get("/api/requests").param("breached", "true"))
                .andExpect(jsonPath("$.data.content[*].requestNo", contains("REQ-2026-000005", "REQ-2026-000008")));
        mvc.perform(get("/api/requests").param("archived", "true"))
                .andExpect(jsonPath("$.data.content[*].requestNo", contains("REQ-2026-000001")));
    }

    @Test
    void sortByPriorityUsesBusinessOrder() throws Exception {
        mvc.perform(get("/api/requests").param("sort", "priority,desc").param("sort", "requestNo,asc").param("size", "4"))
                .andExpect(jsonPath("$.data.content[*].priority", contains("CRITICAL", "HIGH", "HIGH", "HIGH")))
                .andExpect(jsonPath("$.data.sort").value("priority,desc;requestNo,asc"));
    }

    @Test
    void keywordSearchUsesTextIndexOrRequestNumber() throws Exception {
        mvc.perform(get("/api/requests").param("q", "laptops"))   // stemming: "laptops" finds "laptop"
                .andExpect(jsonPath("$.data.content[*].requestNo", contains("REQ-2026-000003")));
        mvc.perform(get("/api/requests").param("q", "REQ-2026-000005"))
                .andExpect(jsonPath("$.data.content[*].requestNo", contains("REQ-2026-000005")));
        mvc.perform(get("/api/requests").param("q", "000009"))
                .andExpect(jsonPath("$.data.content[*].requestNo", contains("REQ-2026-000009")));
    }

    @Test
    void invalidSearchInputReturns400WithTheField() throws Exception {
        mvc.perform(get("/api/requests").param("sort", "passwordHash,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
        mvc.perform(get("/api/requests").param("from", "2026-12-01").param("to", "2026-11-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dateRange"));
        mvc.perform(get("/api/requests").param("from", "yesterday"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("from"));
        mvc.perform(get("/api/requests").param("priority", "HIGH,URGENT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("priority[1]"));
    }

    @Test
    void dashboardCountsEverythingForAdmin() throws Exception {
        mvc.perform(get("/api/dashboard/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(11))
                .andExpect(jsonPath("$.data.breached").value(2))
                .andExpect(jsonPath("$.data.byStatus.PENDING").value(2))
                .andExpect(jsonPath("$.data.byPriority.CRITICAL").value(1))
                .andExpect(jsonPath("$.data.avgDecisionHours", is(org.hamcrest.Matchers.greaterThan(0.0))));
    }
}
