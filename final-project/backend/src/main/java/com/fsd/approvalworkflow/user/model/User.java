package com.fsd.approvalworkflow.user.model;

import java.time.Instant;

import com.fsd.approvalworkflow.security.CurrentUser;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * An account, stored in the `users` collection (Stage 1, 03-database-design.md §4.1).
 * passwordHash is a BCrypt hash. The plain password is never stored and never returned.
 */
@Document(collection = "users")
public class User {

    @Id
    private String id;
    private String name;
    private String email;           // always lowercase (unique index uk_users_email, BR-13)
    private String passwordHash;
    private Role role;
    private boolean active;
    private int activeRequestCount; // used from Stage 6 (BR-06)
    private Instant lastLoginAt;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    @Version
    private Long version;

    public CurrentUser toCurrentUser() {
        return new CurrentUser(id, name, email, role);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getActiveRequestCount() { return activeRequestCount; }
    public void setActiveRequestCount(int activeRequestCount) { this.activeRequestCount = activeRequestCount; }

    public Instant getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(Instant lastLoginAt) { this.lastLoginAt = lastLoginAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
