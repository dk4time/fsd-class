package com.fsd.approvalworkflow.workflow;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/**
 * The state machine through the API (Stage 1, 02 §3-§7). Sample data: every USER already has
 * 1 active request and the limit is 1, which is exactly scenario S1.
 */
@SpringBootTest
class WorkflowApiTest {

    private static final String R = "/api/requests/";
    private static final String ASHA_DRAFT = "6744c0a1f1a2b3c4d5e6f704";        // 000004 DRAFT, LOW
    private static final String ASHA_PENDING_RAVI = "6744c0a1f1a2b3c4d5e6f703"; // 000003 PENDING, reviewer Ravi
    private static final String KARTHIK_ESCALATED = "6744c0a1f1a2b3c4d5e6f705"; // 000005 ESCALATED, breached, Meena
    private static final String DIVYA_PENDING_MEENA = "6744c0a1f1a2b3c4d5e6f709";
    private static final String KARTHIK_APPROVED = "6744c0a1f1a2b3c4d5e6f706";  // 000006 APPROVED
    private static final String SURESH_CLOSED = "6744c0a1f1a2b3c4d5e6f711";     // 000011 CLOSED, not archived
    private static final String MEENA_ID = "6744b0a1f1a2b3c4d5e6f003";
    private static final String ASHA_ID = "6744b0a1f1a2b3c4d5e6f004";

    @Autowired private WebApplicationContext ctx;
    @Autowired private DatabaseInitializer database;

    private MockMvc asha, ravi, meena, admin;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();
        asha = TestAuth.as(ctx, "asha@approvalflow.test");
        ravi = TestAuth.as(ctx, "ravi.reviewer@approvalflow.test");
        meena = TestAuth.as(ctx, "meena.reviewer@approvalflow.test");
        admin = TestAuth.as(ctx, "admin@approvalflow.test");
    }

    private void raiseLimitTo(int limit) throws Exception {
        String body = """
                {"slaHours": {"CRITICAL": 8, "HIGH": 24, "MEDIUM": 48, "LOW": 72},
                 "maxActiveRequestsPerUser": %d, "autoCloseAfterDays": 7, "archiveAfterDays": 30}
                """.formatted(limit);
        admin.perform(put("/api/admin/config").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ submit

    @Test
    void submitIsBlockedByTheActiveRequestLimit() throws Exception {   // S1, BR-06
        asha.perform(post(R + ASHA_DRAFT + "/submit"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACTIVE_REQUEST_LIMIT"));
    }

    @Test
    void submitAssignsLeastLoadedReviewerAndSetsSla() throws Exception {  // T3, FR-WF-02, FR-SLA-01
        raiseLimitTo(2);
        asha.perform(post(R + ASHA_DRAFT + "/submit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.assignedReviewer.name").value("Meena Iyer")) // 1 open each; tie -> name
                .andExpect(jsonPath("$.data.sla.breached").value(false))
                .andExpect(jsonPath("$.data.sla.dueAt").isString())
                .andExpect(jsonPath("$.data.history[1].action").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.allowedActions", empty()));
        asha.perform(post(R + ASHA_DRAFT + "/submit"))                   // already PENDING
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ decisions

    @Test
    void assignedReviewerApprovesAndOthersCannot() throws Exception {    // T4, BR-07, S2
        meena.perform(post(R + ASHA_PENDING_RAVI + "/approve"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ASSIGNED"));
        ravi.perform(post(R + ASHA_PENDING_RAVI + "/approve").contentType(MediaType.APPLICATION_JSON).content("{\"remarks\": \"Within budget\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.decision.by.name").value("Ravi Kumar"))
                .andExpect(jsonPath("$.data.decision.reason").value("Within budget"));
        ravi.perform(post(R + ASHA_PENDING_RAVI + "/reject").contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"Changed my mind after all\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REQUEST_FINALIZED"));
        // the decision freed Asha's slot: she can now submit her draft (limit 1)
        asha.perform(post(R + ASHA_DRAFT + "/submit")).andExpect(status().isOk());
    }

    @Test
    void rejectNeedsAReason() throws Exception {                         // BR-04, S5
        meena.perform(post(R + DIVYA_PENDING_MEENA + "/reject").contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"no\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("reason"));
        meena.perform(post(R + DIVYA_PENDING_MEENA + "/reject").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Integration is planned for next quarter\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
    }

    @Test
    void escalatedRequestsAreForAdminOnlyAndStayBreached() throws Exception {  // T7, BR-08, BR-09, S3, S7
        meena.perform(post(R + KARTHIK_ESCALATED + "/approve"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("only an ADMIN")));
        admin.perform(post(R + KARTHIK_ESCALATED + "/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.sla.breached").value(true));
    }

    // ------------------------------------------------------------------ invalid transitions and allowedActions

    @Test
    void invalidTransitionsAreRejected() throws Exception {              // BR-01, S4, S8
        admin.perform(post(R + ASHA_PENDING_RAVI + "/close"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        asha.perform(post(R + ASHA_PENDING_RAVI + "/submit"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        asha.perform(put(R + ASHA_PENDING_RAVI).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Changed after submit\", \"description\": \"Not allowed any more.\", \"category\": \"IT\", \"priority\": \"LOW\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_EDITABLE"));
        asha.perform(post(R + ASHA_DRAFT + "/approve"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_ACTION"));
    }

    @Test
    void allowedActionsDependOnRoleAndStatus() throws Exception {        // FR-WF-04
        asha.perform(get(R + ASHA_DRAFT)).andExpect(jsonPath("$.data.allowedActions", contains("EDIT", "DELETE", "SUBMIT")));
        ravi.perform(get(R + ASHA_PENDING_RAVI)).andExpect(jsonPath("$.data.allowedActions", contains("APPROVE", "REJECT")));
        asha.perform(get(R + ASHA_PENDING_RAVI)).andExpect(jsonPath("$.data.allowedActions", empty()));
        admin.perform(get(R + ASHA_PENDING_RAVI)).andExpect(jsonPath("$.data.allowedActions", contains("REASSIGN")));
        admin.perform(get(R + KARTHIK_ESCALATED)).andExpect(jsonPath("$.data.allowedActions", contains("APPROVE", "REJECT")));
        admin.perform(get(R + KARTHIK_APPROVED)).andExpect(jsonPath("$.data.allowedActions", contains("CLOSE")));
        admin.perform(get(R + SURESH_CLOSED)).andExpect(jsonPath("$.data.allowedActions", contains("ARCHIVE")));
    }

    @Test
    void closeThenArchiveMakesItReadOnly() throws Exception {           // T9, BR-11
        admin.perform(post(R + KARTHIK_APPROVED + "/close")).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CLOSED"));
        admin.perform(post(R + KARTHIK_APPROVED + "/archive")).andExpect(status().isOk()).andExpect(jsonPath("$.data.archived").value(true))
                .andExpect(jsonPath("$.data.allowedActions", empty()));
        admin.perform(post(R + KARTHIK_APPROVED + "/archive"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REQUEST_ARCHIVED"));
    }

    @Test
    void adminReassignsOnlyToActiveReviewers() throws Exception {
        admin.perform(patch(R + ASHA_PENDING_RAVI + "/reviewer").contentType(MediaType.APPLICATION_JSON).content("{\"reviewerId\": \"" + ASHA_ID + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("reviewerId"));
        admin.perform(patch(R + ASHA_PENDING_RAVI + "/reviewer").contentType(MediaType.APPLICATION_JSON).content("{\"reviewerId\": \"" + MEENA_ID + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.assignedReviewer.name").value("Meena Iyer"));
        ravi.perform(get(R + ASHA_PENDING_RAVI)).andExpect(status().isForbidden()); // no longer his
    }

    // ------------------------------------------------------------------ admin rules

    @Test
    void settingsAreValidatedAndAdminCannotLockThemselvesOut() throws Exception {  // BR-14
        String unordered = """
                {"slaHours": {"CRITICAL": 48, "HIGH": 24, "MEDIUM": 48, "LOW": 72},
                 "maxActiveRequestsPerUser": 1, "autoCloseAfterDays": 7, "archiveAfterDays": 30}
                """;
        admin.perform(put("/api/admin/config").contentType(MediaType.APPLICATION_JSON).content(unordered))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("slaHours"));
        admin.perform(patch("/api/admin/users/6744b0a1f1a2b3c4d5e6f001/status").contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SELF_MODIFICATION"));
        admin.perform(patch("/api/admin/users/" + ASHA_ID + "/role").contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"REVIEWER\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("REVIEWER"));
    }
}
