package com.fsd.approvalworkflow.user.repository;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;

/** Same pattern as RequestSearchRepositoryImpl (Stage 4): add a Criteria only for present filters. */
public class UserSearchRepositoryImpl implements UserSearchRepository {

    private final MongoTemplate mongo;

    public UserSearchRepositoryImpl(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public Page<User> search(Role role, Boolean active, String q, Pageable pageable) {
        List<Criteria> and = new ArrayList<>();
        if (role != null) and.add(where("role").is(role));
        if (active != null) and.add(where("active").is(active));
        if (q != null) {
            // The users collection is small, so a quoted, case-insensitive regex is acceptable here.
            String safe = Pattern.quote(q);
            and.add(new Criteria().orOperator(where("name").regex(safe, "i"), where("email").regex(safe, "i")));
        }
        Query query = and.isEmpty() ? new Query() : new Query(new Criteria().andOperator(and));
        query.fields().exclude("passwordHash"); // never even load it for a list

        List<User> content = mongo.find(Query.of(query).with(pageable), User.class);
        return PageableExecutionUtils.getPage(content, pageable,
                () -> mongo.count(Query.of(query).limit(-1).skip(-1), User.class));
    }
}
