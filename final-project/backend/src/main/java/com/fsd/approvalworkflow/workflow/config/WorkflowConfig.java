package com.fsd.approvalworkflow.workflow.config;

import java.time.Instant;

import com.fsd.approvalworkflow.request.model.UserRef;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

/** The single document { _id: "WORKFLOW", ... } (Stage 1, 03 §4.4). ADMIN edits it; rules read it every time. */
@Document(collection = "workflow_config")
public class WorkflowConfig {

    public static final String ID = "WORKFLOW";

    @Id
    private String id = ID;
    private SlaHours slaHours = SlaHours.DEFAULTS;
    private int maxActiveRequestsPerUser = 1;
    private int autoCloseAfterDays = 7;
    private int archiveAfterDays = 30;
    private UserRef updatedBy;
    private Instant updatedAt;
    @Version
    private Long version;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public SlaHours getSlaHours() { return slaHours; }
    public void setSlaHours(SlaHours slaHours) { this.slaHours = slaHours; }
    public int getMaxActiveRequestsPerUser() { return maxActiveRequestsPerUser; }
    public void setMaxActiveRequestsPerUser(int v) { this.maxActiveRequestsPerUser = v; }
    public int getAutoCloseAfterDays() { return autoCloseAfterDays; }
    public void setAutoCloseAfterDays(int v) { this.autoCloseAfterDays = v; }
    public int getArchiveAfterDays() { return archiveAfterDays; }
    public void setArchiveAfterDays(int v) { this.archiveAfterDays = v; }
    public UserRef getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UserRef updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
