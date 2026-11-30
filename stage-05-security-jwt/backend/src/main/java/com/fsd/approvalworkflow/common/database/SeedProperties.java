package com.fsd.approvalworkflow.common.database;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * app.seed.mode in application.yml:
 *   IF_EMPTY  load the sample data only when the requests collection is empty (default)
 *   ALWAYS    drop and reload on every start (handy in class and in tests)
 *   OFF       never touch the data (production)
 */
@ConfigurationProperties(prefix = "app.seed")
public record SeedProperties(Mode mode) {

    public enum Mode { IF_EMPTY, ALWAYS, OFF }

    public SeedProperties {
        if (mode == null) {
            mode = Mode.IF_EMPTY;
        }
    }
}
