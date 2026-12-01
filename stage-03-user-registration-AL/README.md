# Spring Boot User Registration API (ArrayList)

A beginner-friendly Spring Boot REST API using Java 21, Maven, Spring Web, Validation and Swagger UI.

**No database is used.** Users are stored in a Java `ArrayList` in memory. All users are cleared when the application stops or restarts.

## Requirements

- JDK 21
- Eclipse IDE (Eclipse IDE for Enterprise Java and Web Developers is recommended)
- Spring Tools 4 for Eclipse (optional but recommended)
- Internet connection so Maven can download dependencies

## Import into Eclipse

1. Extract the ZIP.
2. Open Eclipse.
3. Select **File → Import → Maven → Existing Maven Projects**.
4. Browse to the extracted `user-registration` folder.
5. Select the project and click **Finish**.
6. Set the project JRE / compiler compliance to Java 21 if Eclipse has not done so.
7. Wait for Maven dependencies to finish downloading.
8. Open `UserRegistrationApplication.java`.
9. Right-click → **Run As → Java Application**. If Spring Tools is installed, you can also use **Run As → Spring Boot App**.

## Run from a terminal

From the folder containing `pom.xml`:

```bash
mvn spring-boot:run
```

Maven must be installed for this command. You can add Maven Wrapper to the project from Eclipse or a terminal with:

```bash
mvn wrapper:wrapper
```

Then use `./mvnw spring-boot:run` on macOS/Linux or `mvnw.cmd spring-boot:run` on Windows.

## Swagger UI

After the application starts, open:

- http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## API endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/users/register` | Register a user |
| GET | `/api/users` | Get all users |
| GET | `/api/users/{id}` | Get one user |
| PUT | `/api/users/{id}` | Update user details |
| DELETE | `/api/users/{id}` | Delete a user |

## Register request

POST `http://localhost:8080/api/users/register`

```json
{
  "firstName": "Arun",
  "lastName": "Kumar",
  "email": "arun@example.com",
  "password": "StrongPass123",
  "mobileNumber": "9876543210"
}
```

A successful registration returns HTTP 201 Created. The response contains the generated ID and profile fields, but not the password.

## Update request

PUT `http://localhost:8080/api/users/1`

```json
{
  "firstName": "Arun",
  "lastName": "Kumar",
  "email": "arun@example.com",
  "mobileNumber": "9876543210"
}
```

## Design

Controller → Service → ArrayList

- `User`: model class.
- `RegisterRequest` / `UpdateUserRequest`: incoming request DTOs and validation rules.
- `UserResponse`: outgoing response DTO; excludes password.
- `UserController`: REST endpoints.
- `UserService`: registration, duplicate email check, update and delete logic.
- `GlobalExceptionHandler`: consistent validation and application error responses.

Passwords are hashed using BCrypt before being placed in memory. This is a teaching CRUD exercise, not a complete production authentication system. Login, JWT, email verification, password reset, rate limiting and authorization are not included.
