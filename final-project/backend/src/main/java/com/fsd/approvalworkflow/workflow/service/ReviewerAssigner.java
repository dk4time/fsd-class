package com.fsd.approvalworkflow.workflow.service;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.group;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.match;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fsd.approvalworkflow.request.model.ApprovalRequest;
import com.fsd.approvalworkflow.request.model.RequestStatus;
import com.fsd.approvalworkflow.request.model.UserRef;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * FR-WF-02: on submit, pick the active REVIEWER with the fewest PENDING requests (ties: by name).
 * Starts from the reviewers, so a reviewer with zero open work is a candidate (Stage 2, 6.7).
 */
@Component
public class ReviewerAssigner {

    private final UserRepository users;
    private final MongoTemplate mongo;

    public ReviewerAssigner(UserRepository users, MongoTemplate mongo) {
        this.users = users;
        this.mongo = mongo;
    }

    public Optional<UserRef> leastLoaded() {
        List<User> reviewers = users.findByRoleAndActiveTrue(Role.REVIEWER);
        if (reviewers.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Long> openByReviewer = new HashMap<>();
        mongo.aggregate(newAggregation(ApprovalRequest.class,
                        match(where("status").is(RequestStatus.PENDING).and("deleted").is(false)),
                        group("assignedReviewer.userId").count().as("n")), Document.class)
                .forEach(d -> openByReviewer.put(String.valueOf(d.get("_id")), ((Number) d.get("n")).longValue()));

        return reviewers.stream()
                .min(Comparator.<User>comparingLong(u -> openByReviewer.getOrDefault(u.getId(), 0L)).thenComparing(User::getName))
                .map(u -> new UserRef(u.getId(), u.getName()));
    }
}
