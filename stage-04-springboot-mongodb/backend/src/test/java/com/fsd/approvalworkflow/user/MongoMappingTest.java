package com.fsd.approvalworkflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;

/** What actually lands in MongoDB, and what the unique index and @Version do. Uses the repository directly, no HTTP. */
@SpringBootTest
class MongoMappingTest {

    private static final String DIVYA_ID = "6744b0a1f1a2b3c4d5e6f006";

    @Autowired
    private UserRepository repository;

    @Autowired
    private MongoTemplate mongo;

    @Test
    void savedUserIsStoredWithAnObjectIdAndAuditDates() {
        User u = new User();
        u.setName("Mapping Test");
        u.setEmail("mapping.test@approvalflow.test");
        u.setRole(Role.USER);
        u.setActive(true);
        User saved = repository.save(u);

        assertThat(saved.getId()).matches("^[0-9a-f]{24}$");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getVersion()).isZero();

        Document raw = mongo.getCollection("users").find(new Document("email", "mapping.test@approvalflow.test")).first();
        assertThat(raw.get("_id")).isInstanceOf(ObjectId.class);   // a String in Java, an ObjectId in MongoDB
        assertThat(raw.get("role")).isEqualTo("USER");             // enums are stored by name
        repository.deleteById(saved.getId());
    }

    @Test
    void uniqueIndexRejectsADuplicateEmailEvenWithoutTheServiceCheck() {
        User copy = new User();
        copy.setName("Asha Twin");
        copy.setEmail("asha@approvalflow.test");
        copy.setRole(Role.USER);
        assertThatThrownBy(() -> repository.save(copy)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void staleSaveIsRejectedByVersion() {
        User tabA = repository.findById(DIVYA_ID).orElseThrow();
        User tabB = repository.findById(DIVYA_ID).orElseThrow();

        tabA.setName("Divya Menon (saved from tab A)");
        repository.save(tabA);                          // version 0 -> 1

        tabB.setName("Divya Menon (saved from tab B)"); // still holds version 0
        assertThatThrownBy(() -> repository.save(tabB)).isInstanceOf(OptimisticLockingFailureException.class);

        User stored = repository.findById(DIVYA_ID).orElseThrow();
        assertThat(stored.getName()).isEqualTo("Divya Menon (saved from tab A)");

        stored.setName("Divya Menon");                  // put it back for the other tests
        repository.save(stored);
    }

    @Test
    void derivedQueryFindsByEmail() {
        assertThat(repository.findByEmail("karthik@approvalflow.test")).get()
                .extracting(User::getName).isEqualTo("Karthik Raj");
    }
}
