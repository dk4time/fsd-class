package com.fsd.approvalworkflow.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * One server clock for the whole application (BR-12: server time only).
 * Services ask this bean for "now" instead of calling Instant.now() directly,
 * so tests can replace it with a fixed clock (used heavily in Stages 6 and 7).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
