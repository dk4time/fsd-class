package com.fsd.approvalworkflow.workflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

/** FR-AUD-01/02 and BR-10. */
@SpringBootTest
class AuditApiTest {

    @Autowired private WebApplicationContext ctx;
    @Autowired private DatabaseInitializer database;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();
    }

    @Test
    void criticalActionsAreAuditedAndSearchable() throws Exception {
        MockMvc ravi = TestAuth.as(ctx, "ravi.reviewer@approvalflow.test");
        ravi.perform(post("/api/requests/6744c0a1f1a2b3c4d5e6f703/approve")).andExpect(status().isOk());

        MockMvc admin = TestAuth.as(ctx, "admin@approvalflow.test");
        admin.perform(get("/api/admin/audit-logs").param("entityId", "REQ-2026-000003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].action").value("REQUEST_APPROVED"))     // newest first
                .andExpect(jsonPath("$.data.content[0].actor.email").value("ravi.reviewer@approvalflow.test"));
        admin.perform(get("/api/admin/audit-logs").param("action", "LOGIN_SUCCESS").param("size", "1"))
                .andExpect(jsonPath("$.data.content[0].actor.email").value("admin@approvalflow.test"));
    }

    @Test
    void auditLogCannotBeDeletedAndIsAdminOnly() throws Exception {
        MockMvc admin = TestAuth.as(ctx, "admin@approvalflow.test");
        admin.perform(delete("/api/admin/audit-logs")).andExpect(status().isMethodNotAllowed());
        MockMvc asha = TestAuth.as(ctx, "asha@approvalflow.test");
        asha.perform(get("/api/admin/audit-logs")).andExpect(status().isForbidden());
    }
}
