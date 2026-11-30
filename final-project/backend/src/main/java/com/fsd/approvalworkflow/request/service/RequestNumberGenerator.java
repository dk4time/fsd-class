package com.fsd.approvalworkflow.request.service;

import static org.springframework.data.mongodb.core.FindAndModifyOptions.options;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import com.fsd.approvalworkflow.request.model.Counter;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Human-readable request numbers: REQ-2026-000014 (FR-REQ-02).
 *
 * The Java version of the Stage 2 mongosh command:
 *   db.counters.findOneAndUpdate({_id: "requestNo-2026"}, {$inc: {seq: 1}}, {upsert: true, returnDocument: "after"})
 * Atomic in MongoDB, so two app instances can never hand out the same number.
 */
@Component
public class RequestNumberGenerator {

    private final MongoTemplate mongo;
    private final Clock clock;

    public RequestNumberGenerator(MongoTemplate mongo, Clock clock) {
        this.mongo = mongo;
        this.clock = clock;
    }

    public String next() {
        int year = ZonedDateTime.now(clock.withZone(ZoneOffset.UTC)).getYear();
        Counter counter = mongo.findAndModify(
                query(where("_id").is("requestNo-" + year)),
                new Update().inc("seq", 1),
                options().upsert(true).returnNew(true),
                Counter.class);
        return String.format("REQ-%d-%06d", year, counter.seq());
    }
}
