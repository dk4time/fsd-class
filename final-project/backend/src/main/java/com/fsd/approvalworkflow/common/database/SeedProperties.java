package com.fsd.approvalworkflow.common.database;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * app.seed.mode in application.yml:
 *   IF_EMPTY  load the sample data only when the requests collection is empty (default)
 *   ALWAYS    drop and reload on every start (handy in class and in tests)
 *   OFF       never touch the data (production)
 *
 * app.seed.shift-dates-to-now (demo only): move every sample date so that SAMPLE_REFERENCE becomes
 * "now". The demo then behaves the same whatever the date of the class.
 */
@ConfigurationProperties(prefix = "app.seed")
public record SeedProperties(Mode mode, boolean shiftDatesToNow) {

    /** The sample data was written as if "now" were this moment (Stage 1, sample-data/README.md). */
    public static final java.time.Instant SAMPLE_REFERENCE = java.time.Instant.parse("2026-11-29T12:00:00Z");

    public enum Mode { IF_EMPTY, ALWAYS, OFF }

    public SeedProperties {
        if (mode == null) {
            mode = Mode.IF_EMPTY;
        }
    }
}
