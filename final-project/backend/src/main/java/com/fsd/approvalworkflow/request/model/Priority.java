package com.fsd.approvalworkflow.request.model;

/**
 * Request priority. Decides the SLA hours in Stage 7 (CRITICAL 8, HIGH 24, MEDIUM 48, LOW 72).
 *
 * rank() gives the business order. Sorting the stored text alphabetically would give
 * CRITICAL, HIGH, LOW, MEDIUM, which is wrong, so requests also store priorityRank.
 */
public enum Priority {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
    CRITICAL(4);

    private final int rank;

    Priority(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }
}
