package com.fsd.approvalworkflow.user.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.fsd.approvalworkflow.common.util.IdGenerator;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.stereotype.Repository;

/**
 * STAGE 3 ONLY - TEMPORARY STORAGE.
 *
 * Data lives in a map inside the JVM, so it is lost on every restart. The final project
 * must NOT store data like this (General Instructions, rule 2: no in-memory storage).
 * We use it so this stage can focus on the API layer; Stage 4 deletes this class.
 *
 * - ConcurrentHashMap: Tomcat serves requests on many threads at once.
 * - Copies in and out: callers cannot change stored data without calling save(),
 *   which is how a real database behaves.
 */
@Repository
public class InMemoryUserRepository implements UserRepository {

    private final Map<String, User> store = new ConcurrentHashMap<>();

    @Override
    public User save(User user) {
        User toStore = user.copy();
        if (toStore.getId() == null) {
            toStore.setId(IdGenerator.newId());
        }
        store.put(toStore.getId(), toStore);
        return toStore.copy();
    }

    @Override
    public Optional<User> findById(String id) {
        return Optional.ofNullable(store.get(id)).map(User::copy);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return store.values().stream().filter(u -> u.getEmail().equals(email)).findFirst().map(User::copy);
    }

    @Override
    public List<User> findAll() {
        return store.values().stream().map(User::copy).toList();
    }

    @Override
    public void deleteById(String id) {
        store.remove(id);
    }

    @Override
    public long count() {
        return store.size();
    }
}
