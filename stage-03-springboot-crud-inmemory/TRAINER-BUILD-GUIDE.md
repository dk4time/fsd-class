# Stage 3 · Trainer Build Guide: the User API from an Empty Folder

> Trainer copy: remove before sharing the folder (or share it after class as a "how we built it" handout).

This guide rebuilds `backend/` **from nothing**, one file at a time, in the order that works best for live coding. Every step says **which file**, gives **the complete code**, says **what to point out in class**, and ends with a **checkpoint** you can run. The code blocks are the reference project's files, and the guide was replayed from an empty folder: every step compiles, the outputs shown are real, and the result is identical to `backend/`.

**Total live-coding time:** about 4 h 50 min, which fits the two Stage 3 days with time left for the docs, the checklist and the exercises.

## The plan

| Step | Build | Files | Min | You can show |
|---|---|---|---|---|
| 1 | [Create the project](#step-1) | `pom.xml`, `ApprovalWorkflowApplication.java`, `application.yml`, `.gitignore` | 20 | app starts |
| 2 | [The model: Role and User](#step-2) | `Role.java`, `User.java` | 15 | compiles |
| 3 | [Storage: the repository](#step-3) | `IdGenerator.java`, `UserRepository.java`, `InMemoryUserRepository.java` | 20 | compiles |
| 4 | [DTOs and the mapper](#step-4) | `UserPayload.java`, `UserResponse.java`, `UserMapper.java` | 25 | compiles |
| 5 | [The common envelope and the exceptions](#step-5) | `FieldErrorDetail.java`, `ApiResponse.java`, `ErrorCode.java`, `ApiException.java`, `ResourceNotFoundException.java`, `BusinessRuleException.java`, `ForbiddenException.java` | 30 | compiles |
| 6 | [The service: where the rules live](#step-6) | `ClockConfig.java`, `UserService.java` | 30 | compiles |
| 7 | [The controller: the HTTP door](#step-7) | `UserController.java` | 30 | first POST and GET |
| 8 | [Sample data, and what errors look like so far](#step-8) | `UserSeeder.java` | 15 | 7 users; errors not in the envelope yet |
| 9 | [Centralized error handling](#step-9) | `GlobalExceptionHandler.java` | 35 | every error in the envelope |
| 10 | [A custom validation annotation: @ValueOfEnum](#step-10) | `ValueOfEnum.java`, `ValueOfEnumValidator.java` | 25 | field error for a bad role |
| 11 | [Swagger UI](#step-11) | `OpenApiConfig.java` | 15 | Swagger UI |
| 12 | [Automated tests](#step-12) | `UserApiTest.java` | 25 | 15 green tests |
| 13 | [Ready-made calls for the class](#step-13) | `api-tests.http` | 5 | the full checklist |

**Suggested split:** Day 5 = Steps 1–9 (structure, envelope, errors). Day 6 = Steps 10–13 (validation, Swagger, tests), then `docs/04` checklist and exercises.

**Why this order?** Inside out: data first (model, storage), then what the API exchanges (DTOs), then the rules (service), and only then the HTTP door (controller). Errors are handled *after* students have seen ugly default errors in Step 8, so they feel why the handler exists.

## Before class

- JDK 21: `java -version`. IntelliJ IDEA or VS Code with the Java extensions. curl or Postman.
- Run `./mvnw -q -DskipTests package` once in the reference `backend/` on the lab network: the first build downloads Maven and about 60 MB of libraries into `~/.m2`.
- Keep the reference `backend/` open in a second window. If a student falls behind, they copy that step's files from it.
- Port 8080 busy? `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`.

## The finished structure (where every file goes)

```
backend/
├── pom.xml                                   Step 1
├── .gitignore                                Step 1
├── api-tests.http                            Step 13
└── src/
    ├── main/java/com/fsd/approvalworkflow/
    │   ├── ApprovalWorkflowApplication.java  Step 1
    │   ├── common/
    │   │   ├── util/IdGenerator.java         Step 3
    │   │   ├── response/                     Step 5   FieldErrorDetail, ApiResponse
    │   │   ├── exception/                    Step 5   ErrorCode, ApiException, ResourceNotFound, BusinessRule, Forbidden
    │   │   │                                 Step 9   GlobalExceptionHandler
    │   │   └── validation/                   Step 10  ValueOfEnum, ValueOfEnumValidator
    │   ├── config/                           Step 6   ClockConfig · Step 11 OpenApiConfig
    │   └── user/
    │       ├── model/                        Step 2   Role, User
    │       ├── repository/                   Step 3   UserRepository, InMemoryUserRepository
    │       ├── dto/                          Step 4   UserPayload, UserResponse
    │       ├── mapper/                       Step 4   UserMapper
    │       ├── service/                      Step 6   UserService
    │       ├── controller/                   Step 7   UserController
    │       └── seed/                         Step 8   UserSeeder
    ├── main/resources/application.yml        Step 1
    └── test/java/com/fsd/approvalworkflow/user/UserApiTest.java   Step 12
```

In IntelliJ, create a package with right-click on `java` → **New → Package** and type the full name (`com.fsd.approvalworkflow.user.model`); it makes all the folders at once.


---

<a id="step-1"></a>
## Step 1 · Create the project (20 min)

**Goal:** an empty Spring Boot app that starts on port 8080.

**Option A: start.spring.io (show this once in class).** Open https://start.spring.io and choose:

| Field | Value |
|---|---|
| Project | Maven |
| Language | Java |
| Spring Boot | the newest **4.1.x** |
| Group | `com.fsd` |
| Artifact / Name | `approval-workflow-api` |
| Package name | `com.fsd.approvalworkflow` |
| Packaging / Java | Jar / **21** |
| Dependencies | **Spring Web**, **Validation** |

Click **Generate**, unzip it, rename the folder to `backend`, and open it in the IDE. The zip contains `mvnw`, `mvnw.cmd` and `.mvn/`: the Maven wrapper, so nobody has to install Maven.

**Option B: no internet for start.spring.io.** Copy `mvnw`, `mvnw.cmd` and `.mvn/` from the reference `backend/` folder and create the files below by hand.

Then make `pom.xml` exactly like this. Compared with the generated one, it adds **springdoc** (Swagger UI) and pins the versions the course uses.

**File:** `backend/pom.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>4.1.3</version>
        <relativePath/>
    </parent>

    <groupId>com.fsd</groupId>
    <artifactId>approval-workflow-api</artifactId>
    <version>0.3.0</version>
    <name>approval-workflow-api</name>
    <description>Enterprise Approval Workflow API - Stage 3: user CRUD with in-memory storage</description>

    <properties>
        <java.version>21</java.version>
        <springdoc.version>3.2.0</springdoc.version>
    </properties>

    <dependencies>
        <!-- REST controllers, embedded Tomcat, Jackson -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-webmvc</artifactId>
        </dependency>

        <!-- Bean Validation (@NotBlank, @Size, ...) with Hibernate Validator -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>

        <!-- OpenAPI document + Swagger UI at /swagger-ui.html -->
        <dependency>
            <groupId>org.springdoc</groupId>
            <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
            <version>${springdoc.version}</version>
        </dependency>

        <!-- Tests: JUnit 5, AssertJ, MockMvc -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-webmvc-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

Say in class: a *starter* is a bundle of libraries. `webmvc` = REST controllers + embedded Tomcat + Jackson (JSON). `validation` = `@NotBlank`, `@Email`... `springdoc` builds Swagger UI from our code.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/ApprovalWorkflowApplication.java`

```java
package com.fsd.approvalworkflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ApprovalWorkflowApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApprovalWorkflowApplication.class, args);
    }
}
```

The generator creates this. `@SpringBootApplication` = "scan this package and everything under it, and configure Spring Boot". Every class we write must be **inside** `com.fsd.approvalworkflow`, or Spring will not find it.

Delete the generated `src/main/resources/application.properties` and create `application.yml` instead (YAML is easier to read for nested settings).

**File:** `backend/src/main/resources/application.yml`

```yaml
spring:
  application:
    name: approval-workflow-api

server:
  port: 8080
  error:
    include-stacktrace: never   # never leak stack traces to clients

app:
  seed:
    enabled: true               # load the 7 sample users at startup (in memory)

springdoc:
  api-docs:
    path: /v3/api-docs
  swagger-ui:
    path: /swagger-ui.html
    operations-sorter: method
    tags-sorter: alpha
    try-it-out-enabled: true
    display-request-duration: true

logging:
  level:
    com.fsd.approvalworkflow: INFO
```

`app.seed.enabled` is our own setting: Step 8 uses it. `include-stacktrace: never` keeps Java stack traces away from clients.

**File:** `backend/.gitignore`

```text
target/
.idea/
*.iml
.vscode/
.DS_Store
.env
```

`target/` is the build output; never commit it.

#### ✅ Checkpoint

Start the app from the `backend` folder:

```bash
./mvnw spring-boot:run
```

(Windows: `mvnw.cmd spring-boot:run`.) The log ends with `Started ApprovalWorkflowApplication`. There is no controller yet, so any URL is a 404 in Spring's **default** error format. Remember this shape: Step 9 replaces it.

```bash
curl -s http://localhost:8080/api/users
```

Result:

```json
{
  "timestamp": "…",
  "status": 404,
  "error": "Not Found",
  "path": "/api/users"
}
```


---

<a id="step-2"></a>
## Step 2 · The model: Role and User (15 min)

**Goal:** the Java shape of one stored user. Start from the data, not from the controller: everything else is built around it.

Create the package `user` with a sub-package `model`. The feature folder `user/` will end up with seven sub-packages: `model`, `repository`, `dto`, `mapper`, `service`, `controller`, `seed`.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/model/Role.java`

```java
package com.fsd.approvalworkflow.user.model;

/** The three roles of the approval workflow (Stage 1, A-1: each user has exactly one). */
public enum Role {
    USER,
    REVIEWER,
    ADMIN
}
```

An enum, so a role can never be misspelled in Java code. Stored and sent as its name: `"REVIEWER"`.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/model/User.java`

```java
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
```

Say in class: this is the **stored** shape. It is never sent to the client directly (Step 4). `copy()` exists only because Step 3 stores objects in memory; Stage 4 deletes it. Live-coding tip: type the fields, then let the IDE generate getters and setters (IntelliJ: Alt+Insert / Cmd+N).

#### ✅ Checkpoint

Compile: `./mvnw -q compile`. No output means success.


---

<a id="step-3"></a>
## Step 3 · Storage: the repository (20 min)

**Goal:** somewhere to save, find and delete users. First an **interface** (what storage can do), then a temporary **in-memory** class (how). Stage 4 swaps the class for MongoDB and nothing above it changes.

`IdGenerator` lives in `common/`, the package shared by every feature.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/util/IdGenerator.java`

```java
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
```

Ids look like MongoDB ObjectIds (24 hex characters), so the API's id format does not change in Stage 4.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/repository/UserRepository.java`

```java
package com.fsd.approvalworkflow.user.repository;

import java.util.List;
import java.util.Optional;

import com.fsd.approvalworkflow.user.model.User;

/**
 * Storage for users. The method names match Spring Data on purpose: in Stage 4 this becomes
 *
 *     public interface UserRepository extends MongoRepository&lt;User, String&gt; {
 *         Optional&lt;User&gt; findByEmail(String email);
 *     }
 *
 * and UserService keeps working without changes.
 */
public interface UserRepository {

    /** Insert when id is null, otherwise replace. Returns the saved copy (with its id). */
    User save(User user);

    Optional<User> findById(String id);

    Optional<User> findByEmail(String email);

    List<User> findAll();

    void deleteById(String id);

    long count();
}
```

Say in class: the method names (`save`, `findById`, `findAll`, `deleteById`, `count`) are the ones Spring Data uses. That is deliberate.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/repository/InMemoryUserRepository.java`

```java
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
```

Three things to point at: `@Repository` makes it a Spring bean; `ConcurrentHashMap` because Tomcat serves many requests at once; copies in and out, so nobody can change stored data without `save()` (README step 6 is the experiment).

#### ✅ Checkpoint

`./mvnw -q compile`


---

<a id="step-4"></a>
## Step 4 · DTOs and the mapper (25 min)

**Goal:** decide exactly what the API **accepts** and **returns**, separate from what is stored.

| Class | Direction | Has |
|---|---|---|
| `UserPayload` | client → server | only what a client may set: name, email, role, active |
| `UserResponse` | server → client | what a client may see |
| `UserMapper` | both | copies fields across and cleans them up |

The payload is a Java **record**: an immutable class with a constructor, getters (`payload.name()`), `equals` and `toString`, all generated.

Write the payload **with** the standard validation annotations now. The custom `@ValueOfEnum` for `role` comes in Step 10, so for now `role` is only `@NotBlank`.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/dto/UserPayload.java`

```java
package com.fsd.approvalworkflow.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/users and PUT /api/users/{id}: only the fields a client may set.
 *
 * Anything else in the JSON (id, createdAt, updatedAt, ...) is ignored, because this
 * record has no such field: the server owns those values.
 */
@Schema(description = "Fields a client can set on a user")
public record UserPayload(

        @Schema(example = "Lakshmi Rao")
        @NotBlank(message = "Name is required")
        @Size(min = 2, max = 60, message = "Name must be 2 to 60 characters")
        String name,

        @Schema(example = "lakshmi@approvalflow.test")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 100, message = "Email must be at most 100 characters")
        String email,

        @Schema(example = "USER", allowableValues = {"USER", "REVIEWER", "ADMIN"})
        @NotBlank(message = "Role is required")
        String role,

        @Schema(example = "true", description = "Optional. Create: defaults to true. Update: left unchanged when missing.")
        Boolean active) {
}
```

Say in class: there is no `id`, `createdAt` or `updatedAt` here. A client that sends them is simply ignored: the server owns those values. `active` is a `Boolean` (capital B) so that "not sent" (`null`) is different from `false`.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/dto/UserResponse.java`

```java
package com.fsd.approvalworkflow.user.dto;

import java.time.Instant;

import com.fsd.approvalworkflow.user.model.Role;

/** What the API returns for a user (the `data` of the envelope). */
public record UserResponse(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {
}
```

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/mapper/UserMapper.java`

```java
package com.fsd.approvalworkflow.user.mapper;

import java.util.Locale;

import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;

import org.springframework.stereotype.Component;

/**
 * Converts between DTOs (what the API sees) and the model (what we store).
 * Written by hand so every line is visible; libraries like MapStruct generate this code.
 * It copies values and cleans them up (trim, lower-case email). It makes no decisions.
 */
@Component
public class UserMapper {

    /** Copies the client-editable fields from the payload onto the model. */
    public void applyPayload(UserPayload payload, User target) {
        target.setName(payload.name().trim());
        target.setEmail(normalizeEmail(payload.email()));
        target.setRole(Role.valueOf(payload.role())); // already checked by @ValueOfEnum
        if (payload.active() != null) {
            target.setActive(payload.active());
        }
    }

    public UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isActive(), u.getCreatedAt(), u.getUpdatedAt());
    }

    /** "  Asha@ApprovalFlow.TEST " and "asha@approvalflow.test" are the same account. */
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
```

`@Component` makes it a bean that the service can receive. It trims the name and lower-cases the email: `Asha@ApprovalFlow.TEST` and `asha@approvalflow.test` must be the same account. `Role.valueOf` is safe only after validation; Step 8 shows what happens before Step 10 fixes it.

#### ✅ Checkpoint

`./mvnw -q compile`


---

<a id="step-5"></a>
## Step 5 · The common envelope and the exceptions (30 min)

**Goal:** one response shape for **every** answer, and a small set of exceptions that services throw. This is the `common/` package; it is copied unchanged into every later stage and into the students' own projects.

```json
{ "success": true, "status": 200, "code": null, "message": "User fetched", "data": { ... },
  "errors": null, "timestamp": "...", "path": "/api/users/..." }
```

Write the envelope first.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/response/FieldErrorDetail.java`

```java
package com.fsd.approvalworkflow.common.response;

/** One invalid field (or query/path parameter) in a 400 VALIDATION_FAILED response. */
public record FieldErrorDetail(String field, String message) {
}
```

One entry of `errors[]` in a 400 response: `{ "field": "email", "message": "..." }`.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/response/ApiResponse.java`

```java
package com.fsd.approvalworkflow.common.response;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fsd.approvalworkflow.common.exception.ErrorCode;

import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The common envelope for EVERY response, success or error (NFR-04).
 *
 * <pre>
 * { "success": true, "status": 200, "code": null, "message": "...", "data": {...},
 *   "errors": null, "timestamp": "2026-11-29T10:00:00Z", "path": "/api/users" }
 * </pre>
 *
 * Controllers use {@link #ok} and {@link #created}; the GlobalExceptionHandler uses {@link #error}.
 * The frontend can always read {@code success}, {@code message} and {@code data} the same way.
 */
@JsonPropertyOrder({"success", "status", "code", "message", "data", "errors", "timestamp", "path"})
public record ApiResponse<T>(
        boolean success,
        int status,
        String code,
        String message,
        T data,
        List<FieldErrorDetail> errors,
        Instant timestamp,
        String path) {

    public static <T> ApiResponse<T> ok(String message, T data) {
        return success(HttpStatus.OK, message, data);
    }

    public static <T> ApiResponse<T> created(String message, T data) {
        return success(HttpStatus.CREATED, message, data);
    }

    public static ApiResponse<Void> error(ErrorCode code, String message, List<FieldErrorDetail> errors, String path) {
        return new ApiResponse<>(false, code.status().value(), code.name(), message, null, errors, Instant.now(), path);
    }

    private static <T> ApiResponse<T> success(HttpStatus status, String message, T data) {
        return new ApiResponse<>(true, status.value(), null, message, data, null, Instant.now(), currentPath());
    }

    /** The path of the HTTP request being handled, e.g. "/api/users/6744...". */
    private static String currentPath() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest().getRequestURI();
        }
        return null;
    }
}
```

Say in class: controllers only ever call `ApiResponse.ok(...)` or `ApiResponse.created(...)`. `error(...)` is for the exception handler in Step 9. `@JsonPropertyOrder` keeps the fields in the same order in every response.

Now the error codes. A service never chooses an HTTP status number; it chooses a **code**, and the code knows its status. The list already contains the codes later stages need, so the contract stays in one place. This stage uses `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`, `UNSUPPORTED_MEDIA_TYPE`, `EMAIL_EXISTS` and `INTERNAL_ERROR`.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/exception/ErrorCode.java`

```java
package com.fsd.approvalworkflow.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Every error the API can return, with its HTTP status.
 * The list matches the Stage 1 API contract (docs/04-api-contract.md §2), so the
 * frontend can switch on {@code code} instead of parsing messages.
 * Codes for later stages are already here so the contract stays in one place.
 */
public enum ErrorCode {

    // 400 - the client sent something invalid
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Malformed request"),

    // 401 - not logged in (Stage 5)
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication required"),
    BAD_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password"),

    // 403 - logged in, but not allowed
    FORBIDDEN_ACTION(HttpStatus.FORBIDDEN, "Your role is not allowed to perform this action"),
    NOT_OWNER(HttpStatus.FORBIDDEN, "You can only access your own requests"),
    NOT_ASSIGNED(HttpStatus.FORBIDDEN, "This request is not assigned to you"),
    ACCOUNT_INACTIVE(HttpStatus.FORBIDDEN, "This account is inactive"),

    // 404, 405, 415
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method not supported for this endpoint"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content type not supported; use application/json"),

    // 409 - business rule violations
    INVALID_TRANSITION(HttpStatus.CONFLICT, "This action is not allowed in the current status"),
    NOT_EDITABLE(HttpStatus.CONFLICT, "Only DRAFT requests can be changed"),
    REQUEST_FINALIZED(HttpStatus.CONFLICT, "Finalized requests cannot be modified"),
    ACTIVE_REQUEST_LIMIT(HttpStatus.CONFLICT, "Active request limit reached"),
    REQUEST_ARCHIVED(HttpStatus.CONFLICT, "Archived requests are read-only"),
    EMAIL_EXISTS(HttpStatus.CONFLICT, "Email is already registered"),
    SELF_MODIFICATION(HttpStatus.CONFLICT, "You cannot change your own role or status"),
    NO_REVIEWER_AVAILABLE(HttpStatus.CONFLICT, "No active reviewer is available"),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "The record was changed by someone else; reload and try again"),

    // 500
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on the server");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
```

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/exception/ApiException.java`

```java
package com.fsd.approvalworkflow.common.exception;

/**
 * Base class for every error we throw on purpose.
 * The GlobalExceptionHandler turns it into the common error response,
 * using the HTTP status that belongs to the {@link ErrorCode}.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage());
    }

    public ApiException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
```

The base class: an exception that carries an `ErrorCode`. It extends `RuntimeException`, so methods do not need `throws` clauses.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/exception/ResourceNotFoundException.java`

```java
package com.fsd.approvalworkflow.common.exception;

/** 404: the record does not exist (or is soft-deleted, which looks the same to the client). */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String resource, String id) {
        super(ErrorCode.NOT_FOUND, resource + " not found: " + id);
    }
}
```

404. Used as `throw new ResourceNotFoundException("User", id)`.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/exception/BusinessRuleException.java`

```java
package com.fsd.approvalworkflow.common.exception;

/** 409: the request is valid, but a business rule (BR-xx) does not allow it right now. */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
}
```

409: the request is valid, but a rule does not allow it (e.g. the email is taken).

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/exception/ForbiddenException.java`

```java
package com.fsd.approvalworkflow.common.exception;

/** 403: the caller is known but not allowed (wrong role, not the owner, not assigned). */
public class ForbiddenException extends ApiException {

    public ForbiddenException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
}
```

403. Not used until Stage 5 (login and roles), but it belongs to the set, so write it now.

#### ✅ Checkpoint

`./mvnw -q compile`


---

<a id="step-6"></a>
## Step 6 · The service: where the rules live (30 min)

**Goal:** the class that decides. Every rule is here, so every caller (the controller today, a scheduled job later) is checked the same way.

First a `Clock` bean: the service asks it for "now" instead of calling `Instant.now()`, so tests can use a fixed time and every date comes from the **server**.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/config/ClockConfig.java`

```java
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
```

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/service/UserService.java`

```java
package com.fsd.approvalworkflow.user.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.fsd.approvalworkflow.common.exception.BusinessRuleException;
import com.fsd.approvalworkflow.common.exception.ErrorCode;
import com.fsd.approvalworkflow.common.exception.ResourceNotFoundException;
import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.mapper.UserMapper;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.model.User;
import com.fsd.approvalworkflow.user.repository.UserRepository;

import org.springframework.stereotype.Service;

/**
 * All business logic for users lives here, never in the controller.
 *
 * Rules in this stage:
 *   - the user must exist                          -> 404 NOT_FOUND
 *   - an email belongs to one account only (BR-13) -> 409 EMAIL_EXISTS
 *   - id, createdAt and updatedAt are set by the server, never by the client (BR-12)
 * The first failing check throws, and nothing is saved.
 */
@Service
public class UserService {

    private final UserRepository repository;
    private final UserMapper mapper;
    private final Clock clock;

    public UserService(UserRepository repository, UserMapper mapper, Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- create
    public UserResponse create(UserPayload payload) {
        requireEmailFree(payload.email(), null);

        Instant now = clock.instant();
        User user = new User();
        user.setActive(true);                 // default; the payload may override it
        mapper.applyPayload(payload, user);
        user.setCreatedAt(now);               // server-owned values
        user.setUpdatedAt(now);

        return mapper.toResponse(repository.save(user));
    }

    // ---------------------------------------------------------------- list (optional filters)
    public List<UserResponse> list(Role role, Boolean active) {
        return repository.findAll().stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> active == null || u.isActive() == active)
                .sorted(Comparator.comparing(User::getName))
                .map(mapper::toResponse)
                .toList();
        // Filtering a full list in Java is fine for a few records in memory.
        // Stage 4 moves filtering, sorting and paging into the MongoDB query.
    }

    // ---------------------------------------------------------------- get
    public UserResponse get(String id) {
        return mapper.toResponse(load(id));
    }

    // ---------------------------------------------------------------- update
    public UserResponse update(String id, UserPayload payload) {
        User user = load(id);
        requireEmailFree(payload.email(), id);   // keeping your own email is fine

        mapper.applyPayload(payload, user);
        user.setUpdatedAt(clock.instant());
        return mapper.toResponse(repository.save(user));
    }

    // ---------------------------------------------------------------- delete
    public void delete(String id) {
        load(id);                       // 404 if it does not exist
        repository.deleteById(id);
        // A hard delete keeps this stage simple. The real project deactivates users instead
        // (active = false), so their old requests and audit entries still point to someone.
    }

    // ---------------------------------------------------------------- checks

    private User load(String id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    /** BR-13: one account per email, compared without case or spaces. */
    private void requireEmailFree(String email, String ownId) {
        String normalized = UserMapper.normalizeEmail(email);
        repository.findByEmail(normalized)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "Email " + normalized + " is already registered");
                });
    }
}
```

Walk through it method by method:

- **Constructor injection.** Spring passes the repository, mapper and clock in. No `new`, no `@Autowired` on fields.
- **`create`**: check the email is free → new `User` → `active = true` by default → copy the payload → set both dates → save.
- **`list`**: filter (a `null` filter is skipped) → sort by name → map to responses.
- **`update`**: load (404) → email check that skips your own id → copy → `updatedAt` → save.
- **`delete`**: load first, so a missing user is a clear 404 instead of silently nothing.
- **`load` / `requireEmailFree`**: the two checks, written once, used everywhere. They **throw**; they never return error objects.

#### ✅ Checkpoint

`./mvnw -q compile`


---

<a id="step-7"></a>
## Step 7 · The controller: the HTTP door (30 min)

**Goal:** map URLs to service calls. The controller is thin on purpose: read the input, check its shape, call **one** service method, wrap the result.

| Annotation | Does |
|---|---|
| `@RestController` | every method returns data (JSON), not an HTML page |
| `@RequestMapping("/api/users")` | the URL prefix for the whole class |
| `@PostMapping`, `@GetMapping`, `@PutMapping`, `@DeleteMapping` | one method per HTTP verb + URL |
| `@RequestBody` + `@Valid` | read the JSON into a `UserPayload` and run its annotations |
| `@PathVariable` + `@Pattern` | read `{id}` from the URL and check its format |
| `@RequestParam(required = false)` | an optional `?role=` / `?active=` |
| `@ResponseStatus(HttpStatus.CREATED)` | HTTP 201 for create |
| `@Tag`, `@Operation`, `@Parameter` | text for Swagger UI (Step 11) |

For now the `role` query parameter has no `@ValueOfEnum`; Step 10 adds it.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/controller/UserController.java`

```java
package com.fsd.approvalworkflow.user.controller;

import java.util.List;

import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.user.dto.UserPayload;
import com.fsd.approvalworkflow.user.dto.UserResponse;
import com.fsd.approvalworkflow.user.model.Role;
import com.fsd.approvalworkflow.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP layer only: read the input, validate its shape, call the service, wrap the result.
 * No business rules here. They live in UserService, where every caller is checked the same way.
 */
@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
public class UserController {

    /** Ids are 24 lowercase hex characters (the same format MongoDB uses from Stage 4). */
    private static final String ID_PATTERN = "^[0-9a-f]{24}$";
    private static final String ID_MESSAGE = "must be a 24-character hex id";

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @Operation(summary = "Create a user", description = "id and dates are set by the server. 409 EMAIL_EXISTS if the email is taken. Returns 201.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> create(@Valid @RequestBody UserPayload payload) {
        return ApiResponse.created("User created", service.create(payload));
    }

    @Operation(summary = "List users", description = "Optional filters by role and active flag. Sorted by name.")
    @GetMapping
    public ApiResponse<List<UserResponse>> list(
            @Parameter(description = "Optional role filter", example = "REVIEWER")
            @RequestParam(required = false) String role,
            @Parameter(description = "Optional active filter", example = "true")
            @RequestParam(required = false) Boolean active) {
        List<UserResponse> users = service.list(role == null ? null : Role.valueOf(role), active);
        return ApiResponse.ok(users.size() + " user(s) found", users);
    }

    @Operation(summary = "Get one user", description = "404 if it does not exist.")
    @GetMapping("/{id}")
    public ApiResponse<UserResponse> get(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        return ApiResponse.ok("User fetched", service.get(id));
    }

    @Operation(summary = "Update a user", description = "Replaces name, email and role; active is optional. 409 EMAIL_EXISTS if the new email is taken.")
    @PutMapping("/{id}")
    public ApiResponse<UserResponse> update(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id,
                                            @Valid @RequestBody UserPayload payload) {
        return ApiResponse.ok("User updated", service.update(id, payload));
    }

    @Operation(summary = "Delete a user", description = "Removes the user. 404 if it does not exist.")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id) {
        service.delete(id);
        return ApiResponse.ok("User deleted", null);
    }
}
```

Say in class: count the lines with logic in this class. There are none: no `if`, no `try/catch`, no repository. That is the target for every controller.

#### ✅ Checkpoint

Restart the app (Ctrl+C, then `./mvnw spring-boot:run`) and try it with curl, Postman or the `.http` file:

```bash
curl -s -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"  Lakshmi Rao ","email":"Lakshmi@ApprovalFlow.test","role":"USER"}'
```

```bash
curl -s -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"  Lakshmi Rao ","email":"Lakshmi@ApprovalFlow.test","role":"USER"}'
```

Result:

```json
{
  "success": true,
  "status": 201,
  "code": null,
  "message": "User created",
  "data": {
    "id": "6b0ccd9a00000000006823e7",
    "name": "Lakshmi Rao",
    "email": "lakshmi@approvalflow.test",
    "role": "USER",
    "active": true,
    "createdAt": "2026-11-30T01:12:58.521404Z",
    "updatedAt": "2026-11-30T01:12:58.521404Z"
  },
  "errors": null,
  "timestamp": "…",
  "path": "/api/users"
}
```

```bash
curl -s http://localhost:8080/api/users
```

Result:

```json
{
  "success": true,
  "status": 200,
  "code": null,
  "message": "1 user(s) found",
  "data": [
    {
      "id": "6b0ccd9a00000000006823e7",
      "name": "Lakshmi Rao",
      "email": "lakshmi@approvalflow.test",
      "role": "USER",
      "active": true,
      "createdAt": "2026-11-30T01:12:58.521404Z",
      "updatedAt": "2026-11-30T01:12:58.521404Z"
    }
  ],
  "errors": null,
  "timestamp": "…",
  "path": "/api/users"
}
```

201, a server-made id, the name trimmed, the email in lower case. The list now has exactly one user, the one you just created. Restart the app and list again: it is empty. Data in memory does not survive a restart.


---

<a id="step-8"></a>
## Step 8 · Sample data, and what errors look like so far (15 min)

**Goal:** seven users at startup, the same ones (same ids) as the Stage 1 and Stage 2 sample data, so there is something to show from the first click.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/user/seed/UserSeeder.java`

```java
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
```

`CommandLineRunner.run` executes once, after the app has started. `@ConditionalOnProperty` switches it with `app.seed.enabled` from `application.yml`; the tests and production can turn it off.

#### ✅ Checkpoint

Restart and list: 7 users, sorted by name. Then **try to break it**. These three calls show why Step 9 exists:

```bash
curl -s http://localhost:8080/api/users
```

Result (shortened):

```text
message: "7 user(s) found"
data: Asha Nair, Divya Menon, Karthik Raj, Meena Iyer, Priya Sharma, Ravi Kumar, Suresh Babu  (sorted by name)
```

```bash
curl -s -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"A","email":"x","role":"USER"}'
```

Result:

```json
{
  "timestamp": "…",
  "status": 400,
  "error": "Bad Request",
  "path": "/api/users"
}
```

```bash
curl -s -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"Asha Again","email":"ASHA@approvalflow.test","role":"USER"}'
```

Result:

```json
{
  "timestamp": "…",
  "status": 500,
  "error": "Internal Server Error",
  "path": "/api/users"
}
```

```bash
curl -s 'http://localhost:8080/api/users?role=MANAGER'
```

Result:

```json
{
  "timestamp": "…",
  "status": 500,
  "error": "Internal Server Error",
  "path": "/api/users"
}
```

Read them aloud:

- **Invalid body:** 400, but no `errors[]`: the client cannot tell which field is wrong.
- **Duplicate email:** our `BusinessRuleException` became a **500** "Internal Server Error". The rule worked, but the answer is wrong.
- **`?role=MANAGER`:** `Role.valueOf("MANAGER")` threw `IllegalArgumentException`: another 500.

None of them uses our envelope. One class fixes the first two (Step 9); Step 10 fixes the third.


---

<a id="step-9"></a>
## Step 9 · Centralized error handling (35 min)

**Goal:** every exception, ours or Spring's, leaves the API in the envelope with the right status.

`@RestControllerAdvice` = "a class whose `@ExceptionHandler` methods apply to **every** controller". Each method catches one kind of exception and builds an `ApiResponse.error(...)`.

Live-coding order (so students see each one work): `ApiException` first → retry the duplicate (409) → `MethodArgumentNotValidException` → retry the invalid body (400 + `errors[]`) → the rest → `Exception` last, as the safety net. The full class:

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/exception/GlobalExceptionHandler.java`

```java
package com.fsd.approvalworkflow.common.exception;

import java.util.List;
import java.util.UUID;

import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.common.response.FieldErrorDetail;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Centralized error handling: every exception thrown by any controller or service ends up
 * here and leaves the API as the same {@link ApiResponse} error shape.
 *
 * Rule of thumb:
 *  - our own ApiException      -> its ErrorCode decides the status (404 / 403 / 409 ...)
 *  - Spring's own exceptions   -> mapped to 400 / 404 / 405 / 415 with a clear message
 *  - anything else             -> 500 with a reference id; the details go to the log only
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ------------------------------------------------------------------ our exceptions
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApi(ApiException ex, HttpServletRequest req) {
        log.debug("{} {} -> {}: {}", req.getMethod(), req.getRequestURI(), ex.getErrorCode(), ex.getMessage());
        return build(ex.getErrorCode(), ex.getMessage(), null, req);
    }

    // ------------------------------------------------------------------ 400 validation
    /** @Valid @RequestBody failed: one entry per invalid field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleBodyValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<FieldErrorDetail> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldErrorDetail(fe.getField(), fe.getDefaultMessage()))
                .sorted((a, b) -> a.field().compareTo(b.field()))
                .toList();
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed", errors, req);
    }

    /**
     * Constraints on @RequestParam / @PathVariable failed (Spring 6.1+ built-in method validation).
     *
     * Careful: when a method has a constrained @PathVariable AND a @Valid @RequestBody
     * (e.g. PUT /api/users/{id}), Spring validates them together and reports the body here
     * too, as ParameterErrors. Its field errors must be listed per field ("name"), not as one
     * error named after the parameter ("payload").
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleParamValidation(HandlerMethodValidationException ex, HttpServletRequest req) {
        List<FieldErrorDetail> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result instanceof ParameterErrors bodyErrors
                        ? bodyErrors.getFieldErrors().stream().map(fe -> new FieldErrorDetail(fe.getField(), friendlyMessage(fe)))
                        : result.getResolvableErrors().stream()
                                .map(err -> new FieldErrorDetail(result.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .sorted((a, b) -> a.field().compareTo(b.field()))
                .toList();
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed", errors, req);
    }

    /** Constraints checked by @Validated services (not used by controllers here, but handled for completeness). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest req) {
        List<FieldErrorDetail> errors = ex.getConstraintViolations().stream()
                .map(v -> new FieldErrorDetail(lastNode(v.getPropertyPath().toString()), v.getMessage()))
                .toList();
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed", errors, req);
    }

    // ------------------------------------------------------------------ 400 malformed input
    /** Body missing, not JSON, or a value of the wrong type (e.g. "name": {}). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(ErrorCode.MALFORMED_REQUEST, "Request body is missing or is not valid JSON", null, req);
    }

    /** A path or query parameter cannot be converted (e.g. ?page=abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        String message = "Parameter '" + ex.getName() + "' has an invalid value: " + ex.getValue();
        return build(ErrorCode.MALFORMED_REQUEST, message, null, req);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        return build(ErrorCode.MALFORMED_REQUEST, "Missing required parameter '" + ex.getParameterName() + "'", null, req);
    }

    // ------------------------------------------------------------------ 404 / 405 / 415
    /** No controller matches the URL (e.g. GET /api/reqests). */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException ex, HttpServletRequest req) {
        return build(ErrorCode.NOT_FOUND, "No endpoint " + req.getMethod() + " " + req.getRequestURI(), null, req);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return build(ErrorCode.METHOD_NOT_ALLOWED, "Method " + ex.getMethod() + " is not supported for " + req.getRequestURI(), null, req);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        return build(ErrorCode.UNSUPPORTED_MEDIA_TYPE, ErrorCode.UNSUPPORTED_MEDIA_TYPE.defaultMessage(), null, req);
    }

    // ------------------------------------------------------------------ 500 everything else
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex, HttpServletRequest req) {
        String reference = UUID.randomUUID().toString().substring(0, 8);
        log.error("Unexpected error [ref {}] on {} {}", reference, req.getMethod(), req.getRequestURI(), ex);
        // Never send ex.getMessage() or a stack trace to the client: it can leak internals.
        return build(ErrorCode.INTERNAL_ERROR, "Something went wrong. Reference: " + reference, null, req);
    }

    // ------------------------------------------------------------------ helpers
    private ResponseEntity<ApiResponse<Void>> build(ErrorCode code, String message, List<FieldErrorDetail> errors, HttpServletRequest req) {
        return ResponseEntity.status(code.status()).body(ApiResponse.error(code, message, errors, req.getRequestURI()));
    }

    /** Values that could not even be converted (binding failures) get a readable message. */
    private static String friendlyMessage(FieldError fe) {
        if (fe.isBindingFailure()) {
            return "has an invalid value: " + fe.getRejectedValue();
        }
        return fe.getDefaultMessage();
    }

    private static String lastNode(String propertyPath) {
        int dot = propertyPath.lastIndexOf('.');
        return dot >= 0 ? propertyPath.substring(dot + 1) : propertyPath;
    }
}
```

What each handler is for:

| Handler | Catches | Becomes |
|---|---|---|
| `handleApi` | our `ApiException` and subclasses | the status of its `ErrorCode` (404, 409, ...) |
| `handleBodyValidation` | `@Valid @RequestBody` failed | 400 + one `errors[]` entry per field |
| `handleParamValidation` | `@PathVariable` / `@RequestParam` constraints failed | 400 + `errors[]` |
| `handleConstraintViolation` | validation outside controllers | 400 |
| `handleUnreadable` | broken JSON, wrong JSON type | 400 `MALFORMED_REQUEST` |
| `handleTypeMismatch` | `?active=maybe` | 400 `MALFORMED_REQUEST` |
| `handleMissingParam` | a required parameter is missing | 400 |
| `handleNoResource` | URL typo | 404 |
| `handleMethod` | e.g. `PATCH /api/users` | 405 |
| `handleMediaType` | body is not JSON | 415 |
| `handleUnexpected` | anything else (a bug) | 500 with a reference id; details only in the log |

Say in class: why not `try/catch` in each controller method? Every method would repeat it, and someone would forget one. This class covers every endpoint, including the ones written next month.

#### ✅ Checkpoint

Restart and repeat the calls from Step 8, plus two Spring errors:

```bash
curl -s -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"A","email":"x","role":"USER"}'
```

Result:

```json
{
  "success": false,
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Validation failed",
  "data": null,
  "errors": [
    {
      "field": "email",
      "message": "Email must be a valid email address"
    },
    {
      "field": "name",
      "message": "Name must be 2 to 60 characters"
    }
  ],
  "timestamp": "…",
  "path": "/api/users"
}
```

```bash
curl -s -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"Asha Again","email":"ASHA@approvalflow.test","role":"USER"}'
```

Result:

```json
{
  "success": false,
  "status": 409,
  "code": "EMAIL_EXISTS",
  "message": "Email asha@approvalflow.test is already registered",
  "data": null,
  "errors": null,
  "timestamp": "…",
  "path": "/api/users"
}
```

```bash
curl -s http://localhost:8080/api/usres
```

Result:

```json
{
  "success": false,
  "status": 404,
  "code": "NOT_FOUND",
  "message": "No endpoint GET /api/usres",
  "data": null,
  "errors": null,
  "timestamp": "…",
  "path": "/api/usres"
}
```

```bash
curl -s -X PATCH http://localhost:8080/api/users
```

Result:

```json
{
  "success": false,
  "status": 405,
  "code": "METHOD_NOT_ALLOWED",
  "message": "Method PATCH is not supported for /api/users",
  "data": null,
  "errors": null,
  "timestamp": "…",
  "path": "/api/users"
}
```

```bash
curl -s 'http://localhost:8080/api/users?role=MANAGER'
```

Result:

```json
{
  "success": false,
  "status": 500,
  "code": "INTERNAL_ERROR",
  "message": "Something went wrong. Reference: a9cc752a",
  "data": null,
  "errors": null,
  "timestamp": "…",
  "path": "/api/users"
}
```

Everything is in the envelope now. `?role=MANAGER` is a tidy 500 with a reference id, but it is still a 500 for what is really a **client** mistake. The fix belongs in validation, not in the handler.


---

<a id="step-10"></a>
## Step 10 · A custom validation annotation: @ValueOfEnum (25 min)

**Goal:** `"role": "MANAGER"` (body) and `?role=MANAGER` (query) give a 400 that names the field and lists the allowed values.

Why not declare `Role role` in the payload? Then Jackson fails while *reading* the JSON, before validation, and the client gets a vague `MALFORMED_REQUEST` with no field name. Keeping it a `String` with our own check gives a proper field error, together with all the other field errors.

A custom constraint has two parts: the **annotation** and its **validator**.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/validation/ValueOfEnum.java`

```java
package com.fsd.approvalworkflow.common.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Custom constraint: the String must be the name of one of the enum's constants.
 *
 * <pre>
 *   &#64;ValueOfEnum(enumClass = Priority.class)
 *   String priority;     // "HIGH" ok, "high" or "URGENT" -> "must be one of LOW, MEDIUM, HIGH, CRITICAL"
 * </pre>
 *
 * Why not declare the field as the enum type? Jackson would then reject a bad value
 * while reading the JSON, before validation runs, and the client would get a vague
 * "malformed request" instead of a clear message on the right field.
 * Null passes this check on purpose: combine with &#64;NotBlank when the value is required.
 */
@Documented
@Constraint(validatedBy = ValueOfEnumValidator.class)
@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
public @interface ValueOfEnum {

    Class<? extends Enum<?>> enumClass();

    /** Leave empty to get "must be one of A, B, C" automatically. */
    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
```

`@Constraint(validatedBy = ...)` links it to the validator. `message`, `groups` and `payload` are required by the Bean Validation spec; `enumClass` is ours.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/common/validation/ValueOfEnumValidator.java`

```java
package com.fsd.approvalworkflow.common.validation;

import java.util.Arrays;
import java.util.List;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValueOfEnumValidator implements ConstraintValidator<ValueOfEnum, CharSequence> {

    private List<String> allowed;
    private String message;

    @Override
    public void initialize(ValueOfEnum annotation) {
        allowed = Arrays.stream(annotation.enumClass().getEnumConstants()).map(Enum::name).toList();
        message = annotation.message().isBlank()
                ? "must be one of " + String.join(", ", allowed)
                : annotation.message();
    }

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // @NotBlank decides whether the value is required
        }
        if (allowed.contains(value.toString())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}
```

`initialize` runs once per use of the annotation; `isValid` runs for every value. `null` passes on purpose: `@NotBlank` decides whether the value is required.

Now use it in two places.

**Edit:** `backend/src/main/java/com/fsd/approvalworkflow/user/dto/UserPayload.java`. UserPayload: add two imports at the top.

Find:

```java
package com.fsd.approvalworkflow.user.dto;

import io.swagger
```

Replace with:

```java
package com.fsd.approvalworkflow.user.dto;

import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.user.model.Role;

import io.swagger
```

**Edit:** `backend/src/main/java/com/fsd/approvalworkflow/user/dto/UserPayload.java`. UserPayload: annotate `role`.

Find:

```java
        @NotBlank(message = "Role is required")
        String role,
```

Replace with:

```java
        @NotBlank(message = "Role is required")
        @ValueOfEnum(enumClass = Role.class)
        String role,
```

**Edit:** `backend/src/main/java/com/fsd/approvalworkflow/user/controller/UserController.java`. UserController: add the import.

Find:

```java
import com.fsd.approvalworkflow.common.response.ApiResponse;
```

Replace with:

```java
import com.fsd.approvalworkflow.common.response.ApiResponse;
import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
```

**Edit:** `backend/src/main/java/com/fsd/approvalworkflow/user/controller/UserController.java`. UserController: annotate the `role` query parameter.

Find:

```java
@RequestParam(required = false) String role,
```

Replace with:

```java
@RequestParam(required = false) @ValueOfEnum(enumClass = Role.class) String role,
```

#### ✅ Checkpoint

Restart:

```bash
curl -s 'http://localhost:8080/api/users?role=MANAGER'
```

Result:

```json
{
  "success": false,
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Validation failed",
  "data": null,
  "errors": [
    {
      "field": "role",
      "message": "must be one of USER, REVIEWER, ADMIN"
    }
  ],
  "timestamp": "…",
  "path": "/api/users"
}
```

```bash
curl -s -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"A","email":"x","role":"BOSS"}'
```

Result:

```json
{
  "success": false,
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Validation failed",
  "data": null,
  "errors": [
    {
      "field": "email",
      "message": "Email must be a valid email address"
    },
    {
      "field": "name",
      "message": "Name must be 2 to 60 characters"
    },
    {
      "field": "role",
      "message": "must be one of USER, REVIEWER, ADMIN"
    }
  ],
  "timestamp": "…",
  "path": "/api/users"
}
```

Now `UserPayload.java` and `UserController.java` are exactly the reference files. Live demo worth doing: remove `@Valid` from `create()`, send `{"name":"A"}`, and watch a broken user get saved. Put it back.


---

<a id="step-11"></a>
## Step 11 · Swagger UI (15 min)

**Goal:** interactive documentation, generated from the code. Swagger UI already works, because springdoc is in the `pom.xml` and the controller has `@Tag`, `@Operation` and `@Parameter`. This class adds a title and a description at the top of the page.

**File:** `backend/src/main/java/com/fsd/approvalworkflow/config/OpenApiConfig.java`

```java
package com.fsd.approvalworkflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.tags.Tag;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Title and description shown at the top of Swagger UI (http://localhost:8080/swagger-ui.html).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI approvalWorkflowOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Enterprise Approval Workflow API")
                        .version("stage-03")
                        .description("""
                                Stage 3: user CRUD with **in-memory** storage.

                                * Every response uses the common envelope: `success, status, code, message, data, errors, timestamp, path`.
                                * Seven sample users (ADMIN, REVIEWER, USER) are loaded at startup.
                                * Data is lost on restart. Stage 4 replaces the in-memory map with MongoDB.
                                """))
                .addTagsItem(new Tag().name("Users").description("Create, read, update and delete users"));
    }
}
```

#### ✅ Checkpoint

Restart and open **http://localhost:8080/swagger-ui.html**. Five endpoints under **Users**; the example bodies come from `@Schema(example = ...)` on `UserPayload`. Run the live demo script in `docs/04-swagger-testing.md`. The raw OpenAPI JSON is at http://localhost:8080/v3/api-docs (Postman can import it).

```bash
curl -s http://localhost:8080/v3/api-docs
```

Result (shortened):

```text
paths: /api/users, /api/users/{id}   (GET, POST on the first; GET, PUT, DELETE on the second)
```


---

<a id="step-12"></a>
## Step 12 · Automated tests (25 min)

**Goal:** prove every path in one command, and catch it when someone breaks a rule.

`@SpringBootTest` starts the whole app (with the seeded users) inside the test; `@AutoConfigureMockMvc` gives a `MockMvc` that sends HTTP requests without opening a real port. `jsonPath("$.data.email")` reads a value from the JSON response.

The test dependency is already in the `pom.xml` (`spring-boot-starter-webmvc-test`). Create `src/test/java/com/fsd/approvalworkflow/user/UserApiTest.java` (delete the generated `ApprovalWorkflowApplicationTests` if you used start.spring.io):

**File:** `backend/src/test/java/com/fsd/approvalworkflow/user/UserApiTest.java`

```java
package com.fsd.approvalworkflow.user;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end tests of the HTTP API against the seeded in-memory users.
 * Stage 8 explains testing in depth; here they prove the envelope, the validation
 * and every error path work. Each test uses its own email, so the tests do not depend on each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UserApiTest {

    private static final String PRIYA_ID = "6744b0a1f1a2b3c4d5e6f001";   // ADMIN
    private static final String ASHA_EMAIL = "asha@approvalflow.test";

    @Autowired
    private MockMvc mvc;

    private static String body(String name, String email, String role) {
        return """
                {"name": "%s", "email": "%s", "role": "%s"}
                """.formatted(name, email, role);
    }

    private static String uniqueEmail() {
        return "u" + UUID.randomUUID().toString().substring(0, 8) + "@approvalflow.test";
    }

    private String createUser(String email) throws Exception {
        String json = mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("Test User", email, "USER")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.id");
    }

    // ------------------------------------------------------------------ create

    @Test
    void createReturns201AndIgnoresServerOwnedFields() throws Exception {
        String email = uniqueEmail();
        String json = """
                {"name": "  Lakshmi Rao  ", "email": "%s", "role": "REVIEWER",
                 "id": "ffffffffffffffffffffffff", "createdAt": "2000-01-01T00:00:00Z"}
                """.formatted(email.toUpperCase());
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.message").value("User created"))
                .andExpect(jsonPath("$.path").value("/api/users"))
                .andExpect(jsonPath("$.data.id", matchesPattern("^[0-9a-f]{24}$")))
                .andExpect(jsonPath("$.data.id", not(is("ffffffffffffffffffffffff"))))
                .andExpect(jsonPath("$.data.name").value("Lakshmi Rao"))     // trimmed
                .andExpect(jsonPath("$.data.email").value(email))             // lower-cased
                .andExpect(jsonPath("$.data.role").value("REVIEWER"))
                .andExpect(jsonPath("$.data.active").value(true))             // default
                .andExpect(jsonPath("$.data.createdAt", not(is("2000-01-01T00:00:00Z"))));
    }

    @Test
    void createWithInvalidFieldsReturnsEveryFieldError() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("A", "not-an-email", "MANAGER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[*].field").value(contains("email", "name", "role")))
                .andExpect(jsonPath("$.errors[2].message").value("must be one of USER, REVIEWER, ADMIN"));
    }

    @Test
    void duplicateEmailReturns409EvenWithDifferentCase() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body("Asha Again", "ASHA@ApprovalFlow.test", "USER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"))
                .andExpect(jsonPath("$.message").value("Email " + ASHA_EMAIL + " is already registered"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content("{ \"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void wrongContentTypeReturns415() throws Exception {
        mvc.perform(post("/api/users").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    // ------------------------------------------------------------------ list / get

    @Test
    void listFiltersByRoleAndActive() throws Exception {
        mvc.perform(get("/api/users").param("role", "REVIEWER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].role", everyItem(is("REVIEWER"))))
                .andExpect(jsonPath("$.data[*].name", hasItem("Meena Iyer")));
        mvc.perform(get("/api/users").param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].active", everyItem(is(false))))
                .andExpect(jsonPath("$.data[*].name", hasItem("Suresh Babu")));
    }

    @Test
    void listWithUnknownRoleReturns400() throws Exception {
        mvc.perform(get("/api/users").param("role", "MANAGER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("role"));
    }

    @Test
    void getReturnsTheSeededAdmin() throws Exception {
        mvc.perform(get("/api/users/{id}", PRIYA_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Priya Sharma"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
    }

    @Test
    void getUnknownIdReturns404AndBadIdReturns400() throws Exception {
        mvc.perform(get("/api/users/{id}", "aaaaaaaaaaaaaaaaaaaaaaaa"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/users/{id}", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }

    // ------------------------------------------------------------------ update / delete

    @Test
    void updateChangesFieldsAndKeepsActiveWhenMissing() throws Exception {
        String email = uniqueEmail();
        String id = createUser(email);
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body("Promoted User", email, "REVIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User updated"))
                .andExpect(jsonPath("$.data.name").value("Promoted User"))
                .andExpect(jsonPath("$.data.role").value("REVIEWER"))
                .andExpect(jsonPath("$.data.active").value(true));
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Promoted User\", \"email\": \"%s\", \"role\": \"REVIEWER\", \"active\": false}".formatted(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    void updateToSomeoneElsesEmailReturns409() throws Exception {
        String id = createUser(uniqueEmail());
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body("Test User", ASHA_EMAIL, "USER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));
    }

    @Test
    void updateUnknownIdReturns404() throws Exception {
        mvc.perform(put("/api/users/{id}", "aaaaaaaaaaaaaaaaaaaaaaaa").contentType(MediaType.APPLICATION_JSON).content(body("Nobody", uniqueEmail(), "USER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateWithInvalidBodyListsEachField() throws Exception {
        String id = createUser(uniqueEmail());
        mvc.perform(put("/api/users/{id}", id).contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"A\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(contains("email", "name", "role")));
    }

    @Test
    void deleteRemovesTheUser() throws Exception {
        String id = createUser(uniqueEmail());
        mvc.perform(delete("/api/users/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User deleted"))
                .andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(get("/api/users/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/users/{id}", id)).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ framework errors use the envelope too

    @Test
    void unknownEndpointAndWrongMethodUseTheEnvelope() throws Exception {
        mvc.perform(get("/api/usres"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(patch("/api/users"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }
}
```

Each test makes its own email, so the tests do not depend on each other or on their order.

#### ✅ Checkpoint

```bash
./mvnw test
```

Expect `Tests run: 15, Failures: 0`. Then break a rule on purpose (comment out `requireEmailFree(...)` in `create`) and run again: `duplicateEmailReturns409EvenWithDifferentCase` fails. Undo it.

Result:

```text
Tests run: 15, Failures: 0, Errors: 0, Skipped: 0
```


---

<a id="step-13"></a>
## Step 13 · Ready-made calls for the class (5 min)

Last file: the 19 calls from the checklist, clickable in IntelliJ (built in) or VS Code (REST Client extension). Put it in `backend/`.

**File:** `backend/api-tests.http`

```http
### Stage 3 API tests
### Open in IntelliJ IDEA (built in) or VS Code with the "REST Client" extension and click "Send Request".
### The app must be running: ./mvnw spring-boot:run   (7 sample users are loaded at startup)

@base = http://localhost:8080/api/users

### 1. List all users -> 200, 7 users sorted by name
GET {{base}}

### 2. Filter by role -> 200, Meena and Ravi
GET {{base}}?role=REVIEWER

### 3. Filter by role and active -> 200, only Suresh
GET {{base}}?role=USER&active=false

### 4. Unknown role -> 400 VALIDATION_FAILED (field "role")
GET {{base}}?role=MANAGER

### 5. Get one -> 200, Priya Sharma (ADMIN)
GET {{base}}/6744b0a1f1a2b3c4d5e6f001

### 6. Unknown id -> 404 NOT_FOUND
GET {{base}}/aaaaaaaaaaaaaaaaaaaaaaaa

### 7. Badly formed id -> 400 VALIDATION_FAILED (field "id")
GET {{base}}/abc

### 8. Create -> 201. "id" and "createdAt" in the body are ignored: the server owns them.
###    The email is stored in lower case, the name is trimmed, active defaults to true.
POST {{base}}
Content-Type: application/json

{
  "name": "  Lakshmi Rao  ",
  "email": "Lakshmi@ApprovalFlow.test",
  "role": "USER",
  "id": "ffffffffffffffffffffffff",
  "createdAt": "2000-01-01T00:00:00Z"
}

### 9. Create with three invalid fields -> 400 with three entries in "errors"
POST {{base}}
Content-Type: application/json

{ "name": "A", "email": "not-an-email", "role": "MANAGER" }

### 10. Create with an email that exists (different case) -> 409 EMAIL_EXISTS
POST {{base}}
Content-Type: application/json

{ "name": "Asha Again", "email": "ASHA@approvalflow.test", "role": "USER" }

### 11. Update Karthik: promote to REVIEWER -> 200 ("active" missing: unchanged)
PUT {{base}}/6744b0a1f1a2b3c4d5e6f005
Content-Type: application/json

{ "name": "Karthik Raj", "email": "karthik@approvalflow.test", "role": "REVIEWER" }

### 12. Update Karthik: deactivate -> 200, active false
PUT {{base}}/6744b0a1f1a2b3c4d5e6f005
Content-Type: application/json

{ "name": "Karthik Raj", "email": "karthik@approvalflow.test", "role": "REVIEWER", "active": false }

### 13. Update Karthik to Asha's email -> 409 EMAIL_EXISTS
PUT {{base}}/6744b0a1f1a2b3c4d5e6f005
Content-Type: application/json

{ "name": "Karthik Raj", "email": "asha@approvalflow.test", "role": "USER" }

### 14. Delete Suresh -> 200 "User deleted"
DELETE {{base}}/6744b0a1f1a2b3c4d5e6f007

### 15. Get Suresh again -> 404 NOT_FOUND
GET {{base}}/6744b0a1f1a2b3c4d5e6f007

### 16. Broken JSON -> 400 MALFORMED_REQUEST
POST {{base}}
Content-Type: application/json

{ "name": 

### 17. Not JSON -> 415 UNSUPPORTED_MEDIA_TYPE
POST {{base}}
Content-Type: text/plain

hello

### 18. Wrong method -> 405 METHOD_NOT_ALLOWED
PATCH {{base}}

### 19. URL typo -> 404 NOT_FOUND, still in the envelope
GET http://localhost:8080/api/usres
```

#### ✅ Checkpoint

Send calls 1–19 in order and compare with the checklist in `docs/04-swagger-testing.md`. **The project is now identical to the reference `backend/` folder.**


---

## When something goes wrong during live coding

| Symptom | Usual cause | Fix |
|---|---|---|
| `Parameter 0 of constructor in UserService required a bean of type 'UserRepository' that could not be found` | `@Repository` missing on `InMemoryUserRepository`, or the class is outside `com.fsd.approvalworkflow` | add the annotation / move the package |
| The app starts but every URL is 404, even `/api/users` | the controller is in a package outside `com.fsd.approvalworkflow`, or `@RestController` is missing | check the package line at the top of the file |
| `POST` accepts a 1-letter name | `@Valid` missing before `@RequestBody` | add it |
| `@Size` / `@Email` not checked when the field is missing | they let `null` pass | pair them with `@NotBlank` |
| HTTP says 200 but the body says 201 | `@ResponseStatus(HttpStatus.CREATED)` missing on `create` | add it |
| A rule error comes back as 500 | the handler is missing or not annotated `@RestControllerAdvice` | Step 9 |
| `Port 8080 was already in use` | an old run is still going | stop it (Ctrl+C in its terminal), or use another port |
| Changes do not show up | the app was not restarted | restart, or add `spring-boot-devtools` for automatic restarts |
| JSON field names are wrong | a getter is misnamed in `User`, or a record component is misspelled | generate getters with the IDE |
| Tests fail with `Port already in use` | not the case here: MockMvc opens no port; look for a real assertion message above | read the first `expected ... but was` |

## After the build

- Point students to `docs/01-project-structure.md` for the step-by-step flow of every HTTP method, and run the 18-row checklist in `docs/04-swagger-testing.md`.
- Exercises: `exercises/practice.md`; solutions in `TRAINER-NOTES.md`.
- The same seven sub-packages are what students build for their own FSD-xx in exercise E8. Copy `common/` unchanged.
