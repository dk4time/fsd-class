package com.fsd.approvalworkflow.request.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * The main record, stored in the `requests` collection (Stage 1, 03-database-design.md §4.2).
 *
 * What changed from Stage 3 (the fields did not):
 *   @Document          -> this class is stored in the "requests" collection
 *   @Id                -> maps to _id; MongoDB creates an ObjectId on insert
 *   @Version           -> optimistic locking: save() fails if someone saved a newer version meanwhile
 *   @CreatedDate /
 *   @LastModifiedDate  -> filled in by Spring Data auditing (server clock, see MongoConfig)
 *   priorityRank       -> new: lets "sort by priority" mean CRITICAL > HIGH > MEDIUM > LOW
 *   copy()             -> removed: a real database never shares objects with our code
 *
 * Indexes are created by DatabaseInitializer (one place, matching the Stage 1 plan),
 * not with @Indexed annotations here.
 */
@Document(collection = "requests")
public class ApprovalRequest {

    @Id
    private String id;
    private String requestNo;
    private String title;
    private String description;
    private Category category;
    private Priority priority;
    private int priorityRank;
    private RequestStatus status;
    private UserRef createdBy;
    private UserRef assignedReviewer;
    private Instant submittedAt;
    private Sla sla;
    private Instant escalatedAt;
    private Decision decision;
    private Instant closedAt;
    private boolean archived;
    private Instant archivedAt;
    private boolean deleted;
    private Instant deletedAt;
    private List<HistoryEntry> history = new ArrayList<>();

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    @Version
    private Long version;

    // ------------------------------------------------------------------ small domain helpers

    public boolean isOwnedBy(String userId) {
        return createdBy != null && createdBy.userId().equals(userId);
    }

    public boolean isAssignedTo(String userId) {
        return assignedReviewer != null && assignedReviewer.userId().equals(userId);
    }

    /** BR-03: only DRAFT, not archived, can be edited or deleted. */
    public boolean isEditable() {
        return status == RequestStatus.DRAFT && !archived && !deleted;
    }

    public void addHistory(HistoryEntry entry) {
        history.add(entry);
    }

    // ------------------------------------------------------------------ getters and setters

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getRequestNo() { return requestNo; }
    public void setRequestNo(String requestNo) { this.requestNo = requestNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public Priority getPriority() { return priority; }

    /** Also sets priorityRank, so the two can never disagree. */
    public void setPriority(Priority priority) {
        this.priority = priority;
        this.priorityRank = priority == null ? 0 : priority.rank();
    }

    public int getPriorityRank() { return priorityRank; }
    public void setPriorityRank(int priorityRank) { this.priorityRank = priorityRank; }

    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }

    public UserRef getCreatedBy() { return createdBy; }
    public void setCreatedBy(UserRef createdBy) { this.createdBy = createdBy; }

    public UserRef getAssignedReviewer() { return assignedReviewer; }
    public void setAssignedReviewer(UserRef assignedReviewer) { this.assignedReviewer = assignedReviewer; }

    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }

    public Sla getSla() { return sla; }
    public void setSla(Sla sla) { this.sla = sla; }

    public Instant getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(Instant escalatedAt) { this.escalatedAt = escalatedAt; }

    public Decision getDecision() { return decision; }
    public void setDecision(Decision decision) { this.decision = decision; }

    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }

    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }

    public Instant getArchivedAt() { return archivedAt; }
    public void setArchivedAt(Instant archivedAt) { this.archivedAt = archivedAt; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }

    public List<HistoryEntry> getHistory() { return history; }
    public void setHistory(List<HistoryEntry> history) { this.history = history; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
