package com.fsd.approvalworkflow.common.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.security.jwt.RevokedToken;
import com.fsd.approvalworkflow.user.model.User;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.TextIndexDefinition.TextIndexDefinitionBuilder;
import org.springframework.stereotype.Component;

/**
 * Runs once at startup:
 *   1. loads the Stage 1 sample data (depending on app.seed.mode)
 *   2. creates the indexes from the Stage 1 index plan (I-1 to I-8, I-12, I-13)
 *
 * createIndex is idempotent: an index that already exists with the same definition is
 * left alone, so this is safe on every start. (Large production systems usually manage
 * indexes with a migration tool such as Mongock instead.)
 */
@Component
@Order(1) // before AdminBootstrap
public class DatabaseInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);
    private static final List<String> COLLECTIONS = List.of("users", "requests", "audit_logs", "workflow_config", "counters");

    private final MongoTemplate mongo;
    private final SeedProperties seed;
    private final java.time.Clock clock;

    public DatabaseInitializer(MongoTemplate mongo, SeedProperties seed, java.time.Clock clock) {
        this.mongo = mongo;
        this.seed = seed;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        loadSampleData();
        createIndexes();
    }

    /** Drop and reload the sample data, then recreate the indexes. Used by the tests before each test. */
    public void reloadSampleData() throws IOException {
        load();
        createIndexes();
    }

    // ------------------------------------------------------------------ 1. sample data

    private void loadSampleData() throws IOException {
        if (seed.mode() == SeedProperties.Mode.OFF) {
            return;
        }
        boolean empty = mongo.getCollection("requests").countDocuments() == 0;
        if (seed.mode() == SeedProperties.Mode.IF_EMPTY && !empty) {
            log.info("Database '{}' already has data; sample data not loaded", mongo.getDb().getName());
            return;
        }
        load();
    }

    private void load() throws IOException {
        mongo.dropCollection("revoked_tokens");
        for (String name : COLLECTIONS) {
            mongo.dropCollection(name);
            List<Document> docs = readExtendedJsonArray("sample-data/" + name + ".json");
            mongo.getCollection(name).insertMany(docs);
        }
        // The sample data predates priorityRank: compute it with a pipeline update (Stage 2, 3.5).
        mongo.getCollection("requests").updateMany(new Document(), List.of(new Document("$set",
                new Document("priorityRank", new Document("$add", List.of(1,
                        new Document("$indexOfArray", List.of(List.of("LOW", "MEDIUM", "HIGH", "CRITICAL"), "$priority"))))))));
        if (seed.shiftDatesToNow()) {
            shiftSampleDates(Duration.between(SeedProperties.SAMPLE_REFERENCE, clock.instant()));
        }
        log.info("Loaded sample data into '{}' ({} requests)", mongo.getDb().getName(), mongo.getCollection("requests").countDocuments());
    }

    /**
     * Demo only: add the same offset to every date, so relative times stay as designed
     * (a request "submitted yesterday" is still submitted yesterday). Pipeline updates with
     * $add: date + milliseconds = date, and null + anything = null, so empty dates stay empty.
     */
    private void shiftSampleDates(Duration offset) {
        long ms = offset.toMillis();
        Document shift = new Document();
        for (String f : List.of("createdAt", "updatedAt", "submittedAt", "escalatedAt", "closedAt", "archivedAt", "deletedAt")) {
            shift.append(f, add("$" + f, ms));
        }
        shift.append("sla", cond("$sla", new Document("$mergeObjects", List.of("$sla",
                new Document("dueAt", add("$sla.dueAt", ms)).append("breachedAt", add("$sla.breachedAt", ms))))));
        shift.append("decision", cond("$decision", new Document("$mergeObjects", List.of("$decision", new Document("at", add("$decision.at", ms))))));
        shift.append("history", new Document("$map", new Document("input", "$history").append("in",
                new Document("$mergeObjects", List.of("$$this", new Document("at", add("$$this.at", ms)))))));
        mongo.getCollection("requests").updateMany(new Document(), List.of(new Document("$set", shift)));

        mongo.getCollection("users").updateMany(new Document(), List.of(new Document("$set", new Document()
                .append("createdAt", add("$createdAt", ms)).append("updatedAt", add("$updatedAt", ms)).append("lastLoginAt", add("$lastLoginAt", ms)))));
        mongo.getCollection("audit_logs").updateMany(new Document(), List.of(new Document("$set", new Document("at", add("$at", ms)))));
        mongo.getCollection("workflow_config").updateMany(new Document(), List.of(new Document("$set", new Document("updatedAt", add("$updatedAt", ms)))));
        log.info("Demo mode: sample dates shifted by {} so that 29 Nov 2026 12:00 UTC is now", offset);
    }

    private static Document add(String field, long ms) {
        return new Document("$add", List.of(field, ms));
    }

    /** null stays null; otherwise use the shifted value. */
    private static Document cond(String field, Document whenPresent) {
        // Arrays.asList, not List.of: List.of refuses null elements
        return new Document("$cond", java.util.Arrays.asList(new Document("$eq", java.util.Arrays.asList(field, null)), null, whenPresent));
    }

    /** Reads a file like `[ {"_id": {"$oid": "..."}, "at": {"$date": "..."}} ]` (MongoDB Extended JSON). */
    private static List<Document> readExtendedJsonArray(String classpathFile) throws IOException {
        try (InputStream in = new ClassPathResource(classpathFile).getInputStream()) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return Document.parse("{\"docs\": " + json + "}").getList("docs", Document.class);
        }
    }

    // ------------------------------------------------------------------ 2. indexes (Stage 1 plan)

    private void createIndexes() {
        IndexOperations users = mongo.indexOps(User.class);
        users.createIndex(new Index().on("email", Direction.ASC).unique().named("uk_users_email"));                                       // I-1
        users.createIndex(new Index().on("role", Direction.ASC).on("active", Direction.ASC).named("ix_users_role_active"));             // I-2

        IndexOperations revoked = mongo.indexOps(RevokedToken.class);
        revoked.createIndex(new Index().on("jti", Direction.ASC).unique().named("uk_revoked_jti"));                                     // I-12
        revoked.createIndex(new Index().on("expiresAt", Direction.ASC).expire(Duration.ZERO).named("ttl_revoked_expiresAt")); // I-13 (TTL)

        IndexOperations audit = mongo.indexOps(com.fsd.approvalworkflow.audit.model.AuditLog.class);
        audit.createIndex(new Index().on("at", Direction.DESC).named("ix_audit_at"));                                                   // I-9
        audit.createIndex(new Index().on("entityType", Direction.ASC).on("entityId", Direction.ASC).on("at", Direction.DESC)
                .named("ix_audit_entity_at"));                                                                                          // I-10
        audit.createIndex(new Index().on("actor.userId", Direction.ASC).on("at", Direction.DESC).named("ix_audit_actor_at"));          // I-11

        IndexOperations requests = mongo.indexOps(ApprovalRequest.class);
        requests.createIndex(new Index().on("requestNo", Direction.ASC).unique().named("uk_requests_requestNo"));                       // I-3
        requests.createIndex(new Index().on("createdBy.userId", Direction.ASC).on("status", Direction.ASC).on("createdAt", Direction.DESC)
                .named("ix_requests_owner_status_created"));                                                                            // I-4
        requests.createIndex(new Index().on("createdBy.userId", Direction.ASC).on("createdAt", Direction.DESC).on("_id", Direction.DESC)
                .named("ix_requests_owner_created_id"));                                                                                // default "my requests" sort (Stage 4, E3)
        requests.createIndex(new Index().on("assignedReviewer.userId", Direction.ASC).on("status", Direction.ASC).on("sla.dueAt", Direction.ASC)
                .named("ix_requests_reviewer_status_due"));                                                                             // I-5
        requests.createIndex(new Index().on("status", Direction.ASC).on("sla.dueAt", Direction.ASC).named("ix_requests_status_due"));     // I-6
        requests.createIndex(new Index().on("status", Direction.ASC).on("priority", Direction.ASC).on("createdAt", Direction.DESC)
                .named("ix_requests_status_priority_created"));                                                                         // I-7
        requests.createIndex(new TextIndexDefinitionBuilder()
                .onField("title", 3F).onField("description", 1F).named("tx_requests_title_description").build());                     // I-8
        log.info("Indexes ready: users {}, requests {}, revoked_tokens {}",
                users.getIndexInfo().size(), requests.getIndexInfo().size(), revoked.getIndexInfo().size());
    }
}
