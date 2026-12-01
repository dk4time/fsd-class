# User Registration API — Spring Boot + H2

A small beginner project using Java 21, Spring Boot, Maven, Spring Data JPA, H2, Validation and Swagger UI.

## No MongoDB or separate database installation

This project uses the H2 in-memory relational database. Spring Boot starts it with the application. Data is temporary and is cleared when the application stops.

## Requirements

- JDK 21
- IntelliJ IDEA (recommended)
- Internet connection for Maven to download dependencies

## Open and run

1. Extract the ZIP.
2. Open the `user-registration` folder in IntelliJ IDEA.
3. Set Project SDK to JDK 21.
4. Allow IntelliJ to import Maven dependencies.
5. Run `UserRegistrationApplication.java`.

If Maven is installed globally, run:

```bash
mvn spring-boot:run
```

If you want to use Maven Wrapper, generate it once from the project folder:

```bash
mvn wrapper:wrapper
```

Then run `./mvnw spring-boot:run` on macOS/Linux or `mvnw.cmd spring-boot:run` on Windows.

## Swagger UI

Open http://localhost:8080/swagger-ui/index.html

OpenAPI JSON: http://localhost:8080/v3/api-docs

## H2 database console

Open http://localhost:8080/h2-console

Use these settings:
- JDBC URL: `jdbc:h2:mem:userdb`
- User Name: `sa`
- Password: leave blank

## API endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/users/register` | Register user |
| GET | `/api/users` | Get all users |
| GET | `/api/users/{id}` | Get user by ID |
| PUT | `/api/users/{id}` | Update user details |
| DELETE | `/api/users/{id}` | Delete user |

## Registration request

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

Successful response: HTTP 201 Created.

The response contains the generated ID and user profile fields, but never the password. Passwords are hashed using BCrypt before storage.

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

## Learning architecture

Controller → Service → Repository → H2 Database

- Entity: maps Java object to a relational database table.
- DTO: controls incoming and outgoing API data.
- Repository: Spring Data JPA provides database operations.
- Service: contains registration and update business rules.
- Controller: exposes REST endpoints.
- Global exception handler: standardizes validation and error responses.

This is a learning CRUD project, not a complete production authentication system. Login, JWT, email verification, password reset, rate limiting and authorization are intentionally out of scope.
