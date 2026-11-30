package com.fsd.approvalworkflow.request.repository;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.count;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.facet;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.group;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.match;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.project;
import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.fsd.approvalworkflow.dashboard.dto.DashboardStats;
import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.search.RequestFilter;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.ArithmeticOperators;
import org.springframework.data.mongodb.core.aggregation.TypedAggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * MongoTemplate + Criteria: the Java form of the Stage 2 queries.
 *
 * Every condition is added only when its filter is present (Stage 2, 2.16), so one method
 * serves "no filters", "status only", "status + priority + date range + keyword", ...
 */
public class RequestSearchRepositoryImpl implements RequestSearchRepository {

    /** A request number, whole or partial: REQ-2026-000003, REQ-2026-0000, 000003 */
    private static final Pattern REQUEST_NO = Pattern.compile("^(REQ-\\d{4}-\\d{1,6}|\\d{1,6})$", Pattern.CASE_INSENSITIVE);

    private static final Logger log = LoggerFactory.getLogger(RequestSearchRepositoryImpl.class);

    private final MongoTemplate mongo;

    public RequestSearchRepositoryImpl(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    // ------------------------------------------------------------------ search

    @Override
    public Page<ApprovalRequest> search(RequestFilter f, Pageable pageable) {
        Query query = new Query(buildCriteria(f));

        if (f.keyword() != null) {
            if (REQUEST_NO.matcher(f.keyword()).matches()) {
                // "REQ-2026-0000..." -> anchored prefix, which can use the unique index on requestNo (Stage 2, 8.6)
                // "000003"           -> suffix match; scans the index keys, fine for one field
                String prefix = f.keyword().toUpperCase().startsWith("REQ-") ? f.keyword().toUpperCase() : null;
                query.addCriteria(prefix != null
                        ? where("requestNo").regex("^" + Pattern.quote(prefix))
                        : where("requestNo").regex(Pattern.quote(f.keyword()) + "$"));
            } else {
                // Word search on the text index (title weight 3, description weight 1)
                query.addCriteria(TextCriteria.forDefaultLanguage().matching(f.keyword()));
            }
        }

        // Lists never show these, so do not load them (smaller documents over the network)
        query.fields().exclude("description", "history");

        long started = System.nanoTime();
        List<ApprovalRequest> content = mongo.find(Query.of(query).with(pageable), ApprovalRequest.class);
        // The total is only counted when it cannot be worked out from the page itself
        Page<ApprovalRequest> page = PageableExecutionUtils.getPage(content, pageable,
                () -> mongo.count(Query.of(query).limit(-1).skip(-1), ApprovalRequest.class));
        log.debug("search {} -> {} in {} ms", query.getQueryObject(),
                page.getTotalElements(), (System.nanoTime() - started) / 1_000_000);
        return page;
    }

    // ------------------------------------------------------------------ dashboard

    @Override
    public DashboardStats stats(RequestFilter scope) {
        TypedAggregation<ApprovalRequest> aggregation = newAggregation(ApprovalRequest.class,
                match(buildCriteria(scope)),
                facet(count().as("n")).as("total")
                        .and(group("status").count().as("n")).as("byStatus")
                        .and(group("priority").count().as("n")).as("byPriority")
                        .and(match(where("sla.breached").is(true)), count().as("n")).as("breached")
                        .and(match(where("decision").ne(null)),
                                project().and(ArithmeticOperators.Subtract.valueOf("decision.at").subtract("submittedAt")).as("ms"),
                                group().avg("ms").as("avgMs")).as("decisionTime"));

        Document result = mongo.aggregate(aggregation, Document.class).getUniqueMappedResult();
        double avgMs = firstNumber(result, "decisionTime", "avgMs");
        return new DashboardStats(
                (long) firstNumber(result, "total", "n"),
                (long) firstNumber(result, "breached", "n"),
                Math.round(avgMs / 3_600_000 * 10) / 10.0, // hours, one decimal
                toCountMap(result, "byStatus"),
                toCountMap(result, "byPriority"));
    }

    // ------------------------------------------------------------------ shared

    /** Scope + filters. Every list and every count goes through here, so the scope can never be forgotten. */
    private Criteria buildCriteria(RequestFilter f) {
        List<Criteria> and = new ArrayList<>();
        and.add(where("deleted").is(false));
        and.add(where("archived").is(f.archived()));

        if (f.ownerId() != null) and.add(where("createdBy.userId").is(f.ownerId()));
        if (f.reviewerId() != null) and.add(where("assignedReviewer.userId").is(f.reviewerId()));
        if (!f.statuses().isEmpty()) and.add(where("status").in(f.statuses()));
        if (!f.priorities().isEmpty()) and.add(where("priority").in(f.priorities()));
        if (!f.categories().isEmpty()) and.add(where("category").in(f.categories()));

        if (f.createdFrom() != null || f.createdBefore() != null) {
            Criteria created = where("createdAt");
            if (f.createdFrom() != null) created = created.gte(f.createdFrom());
            if (f.createdBefore() != null) created = created.lt(f.createdBefore());
            and.add(created);
        }
        if (f.breached() != null) {
            // "not breached" must also match requests that have no SLA yet (DRAFTs: sla is null)
            and.add(f.breached() ? where("sla.breached").is(true) : where("sla.breached").ne(true));
        }
        return new Criteria().andOperator(and);
    }

    private static double firstNumber(Document result, String facet, String field) {
        List<Document> rows = result.getList(facet, Document.class);
        if (rows == null || rows.isEmpty() || rows.get(0).get(field) == null) {
            return 0;
        }
        return ((Number) rows.get(0).get(field)).doubleValue();
    }

    private static Map<String, Long> toCountMap(Document result, String facet) {
        Map<String, Long> map = new LinkedHashMap<>();
        result.getList(facet, Document.class).stream()
                .sorted((a, b) -> String.valueOf(a.get("_id")).compareTo(String.valueOf(b.get("_id"))))
                .forEach(d -> map.put(String.valueOf(d.get("_id")), ((Number) d.get("n")).longValue()));
        return map;
    }
}
