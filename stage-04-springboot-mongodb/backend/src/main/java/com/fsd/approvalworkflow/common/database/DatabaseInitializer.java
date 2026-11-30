package com.fsd.approvalworkflow.common.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.fsd.approvalworkflow.user.model.User;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.stereotype.Component;

/**
 * Runs once at startup:
 *   1. loads the 7 sample users (depending on app.seed.mode)
 *   2. creates the indexes from the Stage 1 index plan for users (I-1, I-2)
 *
 * createIndex is idempotent: an index that already exists with the same definition is
 * left alone, so this is safe on every start.
 */
@Component
public class DatabaseInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private final MongoTemplate mongo;
    private final SeedProperties seed;

    public DatabaseInitializer(MongoTemplate mongo, SeedProperties seed) {
        this.mongo = mongo;
        this.seed = seed;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        loadSampleData();
        createIndexes();
    }

    // ------------------------------------------------------------------ 1. sample data

    private void loadSampleData() throws IOException {
        if (seed.mode() == SeedProperties.Mode.OFF) {
            return;
        }
        boolean empty = mongo.getCollection("users").countDocuments() == 0;
        if (seed.mode() == SeedProperties.Mode.IF_EMPTY && !empty) {
            log.info("Database '{}' already has users; sample data not loaded", mongo.getDb().getName());
            return;
        }
        mongo.dropCollection(User.class);
        mongo.getCollection("users").insertMany(readExtendedJsonArray("sample-data/users.json"));
        log.info("Loaded sample data into '{}' ({} users)", mongo.getDb().getName(), mongo.getCollection("users").countDocuments());
    }

    /** Reads a file like `[ {"_id": {"$oid": "..."}, "createdAt": {"$date": "..."}} ]` (MongoDB Extended JSON). */
    private static List<Document> readExtendedJsonArray(String classpathFile) throws IOException {
        try (InputStream in = new ClassPathResource(classpathFile).getInputStream()) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return Document.parse("{\"docs\": " + json + "}").getList("docs", Document.class);
        }
    }

    // ------------------------------------------------------------------ 2. indexes (Stage 1 plan)

    private void createIndexes() {
        IndexOperations users = mongo.indexOps(User.class);
        // I-1: BR-13 inside the database. Same as Stage 2: db.users.createIndex({ email: 1 }, { unique: true })
        users.createIndex(new Index().on("email", Direction.ASC).unique().named("uk_users_email"));
        // I-2: "list users by role, active ones" (admin screens, reviewer pick-list)
        users.createIndex(new Index().on("role", Direction.ASC).on("active", Direction.ASC).named("ix_users_role_active"));
        log.info("Indexes ready on 'users': {}", users.getIndexInfo().stream().map(i -> i.getName()).toList());
    }
}
