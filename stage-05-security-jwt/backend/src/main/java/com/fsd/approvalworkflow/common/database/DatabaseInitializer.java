package com.fsd.approvalworkflow.common.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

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
import org.springframework.stereotype.Component;

/**
 * Runs once at startup:
 *   1. loads the 7 sample users, now WITH BCrypt password hashes (depending on app.seed.mode)
 *   2. creates the indexes: users (I-1, I-2, as in Stage 4) and revoked_tokens (I-12, I-13, new)
 */
@Component
@Order(1) // before AdminBootstrap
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
        boolean empty = mongo.getCollection("users").countDocuments() == 0;
        if (seed.mode() == SeedProperties.Mode.IF_EMPTY && !empty) {
            log.info("Database '{}' already has users; sample data not loaded", mongo.getDb().getName());
            return;
        }
        load();
    }

    private void load() throws IOException {
        mongo.dropCollection(RevokedToken.class);
        mongo.dropCollection(User.class);
        mongo.getCollection("users").insertMany(readExtendedJsonArray("sample-data/users.json"));
        log.info("Loaded sample data into '{}' ({} users, password Password@123)",
                mongo.getDb().getName(), mongo.getCollection("users").countDocuments());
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
        users.createIndex(new Index().on("email", Direction.ASC).unique().named("uk_users_email"));                            // I-1
        users.createIndex(new Index().on("role", Direction.ASC).on("active", Direction.ASC).named("ix_users_role_active"));  // I-2

        IndexOperations revoked = mongo.indexOps(RevokedToken.class);
        revoked.createIndex(new Index().on("jti", Direction.ASC).unique().named("uk_revoked_jti"));                          // I-12
        revoked.createIndex(new Index().on("expiresAt", Direction.ASC).expire(Duration.ZERO).named("ttl_revoked_expiresAt")); // I-13 (TTL)
        log.info("Indexes ready: users {}, revoked_tokens {}",
                users.getIndexInfo().stream().map(i -> i.getName()).toList(),
                revoked.getIndexInfo().stream().map(i -> i.getName()).toList());
    }
}
