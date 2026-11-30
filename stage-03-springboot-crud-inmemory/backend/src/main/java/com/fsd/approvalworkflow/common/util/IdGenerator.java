package com.fsd.approvalworkflow.common.util;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * STAGE 3 ONLY. Generates 24-character hex ids that look like MongoDB ObjectIds
 * (8 hex digits of seconds + 16 hex digits of a counter), so the API's ids keep
 * the same format when Stage 4 lets MongoDB create them.
 * Clients must treat ids as opaque strings either way.
 */
public final class IdGenerator {

    private static final AtomicLong COUNTER = new AtomicLong(new SecureRandom().nextInt(1 << 24));

    private IdGenerator() {
    }

    public static String newId() {
        long seconds = System.currentTimeMillis() / 1000;
        return String.format("%08x%016x", seconds, COUNTER.incrementAndGet());
    }
}
