package com.fsd.approvalworkflow.user.seed;

import java.time.Instant;

import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * STAGE 3 ONLY: puts the 7 Stage 1 sample users into memory at startup, with the same ids,
 * so Swagger has something to show from the first click. Stage 4 loads them into MongoDB instead.
 *
 * | Id (ends in) | Name          | Role     | Active |
 * |--------------|---------------|----------|--------|
 * | ...f001      | Priya Sharma  | ADMIN    | yes    |
 * | ...f002      | Ravi Kumar    | REVIEWER | yes    |
 * | ...f003      | Meena Iyer    | REVIEWER | yes    |
 * | ...f004      | Asha Nair     | USER     | yes    |
 * | ...f005      | Karthik Raj   | USER     | yes    |
 * | ...f006      | Divya Menon   | USER     | yes    |
 * | ...f007      | Suresh Babu   | USER     | no     |
 */
@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true")
public class UserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UserSeeder.class);

    private final UserRepository repository;

    public UserSeeder(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        add("f001", "Priya Sharma", "admin@approvalflow.test", Role.ADMIN, true, "2026-10-01T08:00:00Z");
        add("f002", "Ravi Kumar", "ravi.reviewer@approvalflow.test", Role.REVIEWER, true, "2026-10-01T09:00:00Z");
        add("f003", "Meena Iyer", "meena.reviewer@approvalflow.test", Role.REVIEWER, true, "2026-10-01T09:10:00Z");
        add("f004", "Asha Nair", "asha@approvalflow.test", Role.USER, true, "2026-10-02T10:00:00Z");
        add("f005", "Karthik Raj", "karthik@approvalflow.test", Role.USER, true, "2026-10-02T10:30:00Z");
        add("f006", "Divya Menon", "divya@approvalflow.test", Role.USER, true, "2026-10-03T11:00:00Z");
        add("f007", "Suresh Babu", "suresh@approvalflow.test", Role.USER, false, "2026-10-03T11:30:00Z");
        log.info("Seeded {} sample users in memory (Stage 3)", repository.count());
    }

    private void add(String idSuffix, String name, String email, Role role, boolean active, String createdAt) {
        User u = new User();
        u.setId("6744b0a1f1a2b3c4d5e6" + idSuffix);
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(active);
        u.setCreatedAt(Instant.parse(createdAt));
        u.setUpdatedAt(Instant.parse(createdAt));
        repository.save(u);
    }
}
