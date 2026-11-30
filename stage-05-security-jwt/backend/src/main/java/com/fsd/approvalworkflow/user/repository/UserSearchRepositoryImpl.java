package com.fsd.approvalworkflow.user.repository;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.group;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.project;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.sort;
import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.util.List;
import java.util.regex.Pattern;

import com.fsd.approvalworkflow.user.dto.RoleCount;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.aggregation.TypedAggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * MongoTemplate + Criteria: the Java form of the Stage 2 queries.
 * Each condition is added only when its filter is present, so one method serves
 * "no filters", "role only", "role + active + keyword", ...
 */
public class UserSearchRepositoryImpl implements UserSearchRepository {

    private final MongoTemplate mongo;

    public UserSearchRepositoryImpl(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    // ------------------------------------------------------------------ search
    //  mongosh:  db.users.find({ role: "USER", active: true,
    //                            $or: [{ name: /ra/i }, { email: /ra/i }] })
    //                    .sort({ name: 1, _id: 1 }).skip(0).limit(10)
    @Override
    public Page<User> search(UserFilter f, Pageable pageable) {
        Query query = new Query();
        if (f.role() != null) {
            query.addCriteria(where("role").is(f.role()));
        }
        if (f.active() != null) {
            query.addCriteria(where("active").is(f.active()));
        }
        if (f.q() != null && !f.q().isBlank()) {
            // Pattern.quote: the user's text is matched literally, so "a.b" or ".*" cannot become a regex
            String text = Pattern.quote(f.q().trim());
            query.addCriteria(new Criteria().orOperator(
                    where("name").regex(text, "i"),
                    where("email").regex(text, "i")));
        }

        query.fields().exclude("passwordHash"); // a list never even loads the hashes (new in Stage 5)

        List<User> content = mongo.find(Query.of(query).with(pageable), User.class);
        // Count the total only when it cannot be worked out from the page itself
        return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(query, User.class));
    }

    // ------------------------------------------------------------------ stats
    //  mongosh:  db.users.aggregate([
    //              { $group: { _id: "$role", total: { $sum: 1 },
    //                          active: { $sum: { $cond: ["$active", 1, 0] } } } },
    //              { $project: { _id: 0, role: "$_id", total: 1, active: 1 } },
    //              { $sort: { role: 1 } } ])
    @Override
    public List<RoleCount> countByRole() {
        TypedAggregation<User> aggregation = newAggregation(User.class,
                group("role").count().as("total")
                        .sum(ConditionalOperators.when(where("active").is(true)).then(1).otherwise(0)).as("active"),
                project("total", "active").and("_id").as("role").andExclude("_id"),
                sort(Sort.by("role")));
        return mongo.aggregate(aggregation, RoleCount.class).getMappedResults();
    }
}
