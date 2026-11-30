package com.fsd.approvalworkflow.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.repository.RequestRepository;

import org.bson.Document;
import org.bson.types.ObjectId;
import com.fsd.approvalworkflow.common.database.DatabaseInitializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;

/** What actually lands in MongoDB, and what @Version does. Uses the repository directly, no HTTP. */
@SpringBootTest
class MongoMappingTest {

    private static final String DIVYAS_DRAFT = "6744c0a1f1a2b3c4d5e6f710"; // REQ-2026-000010

    @Autowired
    private RequestRepository repository;

    @Autowired
    private MongoTemplate mongo;

    @Autowired
    private DatabaseInitializer database;

    @BeforeEach
    void setUp() throws Exception {
        database.reloadSampleData();
    }

    @Test
    void userIdsAreStoredAsObjectIdsLikeTheSampleData() {
        Document raw = mongo.getCollection("requests").find(new Document("requestNo", "REQ-2026-000003")).first();
        assertThat(raw.get("createdBy", Document.class).get("userId")).isInstanceOf(ObjectId.class);

        ApprovalRequest mapped = repository.findById("6744c0a1f1a2b3c4d5e6f703").orElseThrow();
        assertThat(mapped.getCreatedBy().userId()).isEqualTo("6744b0a1f1a2b3c4d5e6f004"); // back to String in Java
        assertThat(mapped.getPriorityRank()).isEqualTo(2);                                   // MEDIUM, backfilled
    }

    @Test
    void staleSaveIsRejectedByVersion() {
        ApprovalRequest tabA = repository.findById(DIVYAS_DRAFT).orElseThrow();
        ApprovalRequest tabB = repository.findById(DIVYAS_DRAFT).orElseThrow();

        tabA.setTitle("Saved first, from tab A");
        repository.save(tabA);                      // version 1 -> 2

        tabB.setTitle("Saved second, from tab B");  // still holds version 1
        assertThatThrownBy(() -> repository.save(tabB)).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(repository.findById(DIVYAS_DRAFT).orElseThrow().getTitle()).isEqualTo("Saved first, from tab A");
    }
}
