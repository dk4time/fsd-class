package com.fsd.approvalworkflow.audit.service;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import com.fsd.approvalworkflow.audit.model.AuditAction;
import com.fsd.approvalworkflow.audit.model.AuditEntity;
import com.fsd.approvalworkflow.audit.model.AuditLog;
import com.fsd.approvalworkflow.common.paging.PageResponse;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/** Read side of the audit log: newest first, served by indexes I-9, I-10, I-11. */
@Service
public class AuditQueryService {

    private final MongoTemplate mongo;

    public AuditQueryService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public PageResponse<AuditLog> search(AuditSearchParams p, Pageable pageable) {
        List<Criteria> and = new ArrayList<>();
        if (p.action() != null && !p.action().isEmpty()) and.add(where("action").in(p.action().stream().map(AuditAction::valueOf).toList()));
        if (p.actorId() != null) and.add(where("actor.userId").is(new org.bson.types.ObjectId(p.actorId())));
        if (p.entityType() != null) and.add(where("entityType").is(AuditEntity.valueOf(p.entityType())));
        if (p.entityId() != null && !p.entityId().isBlank()) and.add(where("entityId").is(p.entityId().trim()));
        if (p.from() != null || p.to() != null) {
            Criteria at = where("at");
            if (p.from() != null) at = at.gte(p.from().atStartOfDay(ZoneOffset.UTC).toInstant());
            if (p.to() != null) at = at.lt(p.to().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
            and.add(at);
        }
        Query query = and.isEmpty() ? new Query() : new Query(new Criteria().andOperator(and));
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Order.desc("at"), Sort.Order.desc("_id")));
        List<AuditLog> content = mongo.find(Query.of(query).with(newestFirst), AuditLog.class);
        return PageResponse.from(PageableExecutionUtils.getPage(content, newestFirst,
                () -> mongo.count(Query.of(query).limit(-1).skip(-1), AuditLog.class)), e -> e, Sort.by(Sort.Order.desc("at")));
    }
}
