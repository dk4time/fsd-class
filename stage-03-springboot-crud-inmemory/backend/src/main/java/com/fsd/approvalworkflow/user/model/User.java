package com.fsd.approvalworkflow.user.model;

import java.time.Instant;

/**
 * The stored shape of a user (the model). It is never returned to the client directly:
 * the controller returns a UserResponse DTO instead.
 *
 * Plain getters and setters, written out so every line is visible (no Lombok).
 */
public class User {

    private String id;
    private String name;
    private String email;
    private Role role;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;

    /** A separate object with the same values. The in-memory repository stores and hands out copies. */
    public User copy() {
        User c = new User();
        c.id = id;
        c.name = name;
        c.email = email;
        c.role = role;
        c.active = active;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        return c;
    }

    // ------------------------------------------------------------------ getters and setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
