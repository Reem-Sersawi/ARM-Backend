# ARM Watches Shop — Backend & Database

## Overview
Spring Boot REST API for the ARM Watches Shop project. The backend uses PostgreSQL hosted on Neon for relational data and includes Spring Security, Swagger/OpenAPI documentation, and a MongoDB dependency/integration point used by the wider project.

## Technology
- Java (project configured for Java 21; local build was run with Java 25)
- Spring Boot 4.2.0
- Maven Wrapper (`mvnw.cmd`)
- Spring Data JPA / Hibernate
- PostgreSQL (Neon)
- Spring Security
- Swagger UI / OpenAPI
- H2 for the application context test

## Prerequisites
- JDK compatible with the project configuration
- Internet connection for Maven dependencies and Neon database access
- Neon PostgreSQL database credentials
- MongoDB only if the MongoDB-backed functionality is being used

## Configure database credentials
The application reads PostgreSQL credentials from environment variables. Do not commit credentials or send passwords in chat.

PowerShell example (replace the password locally; do not put it in source control):

```powershell
$env:SPRING_DATASOURCE_URL="jdbc:postgresql://YOUR-NEON-HOST:5432/neondb?sslmode=require"
$env:SPRING_DATASOURCE_USERNAME="YOUR-NEON-USERNAME"
$env:SPRING_DATASOURCE_PASSWORD="YOUR-NEON-PASSWORD"
```

The application configuration expects:
- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`

## Run locally (Windows PowerShell)
From the project root:

```powershell
.\mvnw.cmd clean package
.\mvnw.cmd spring-boot:run
```

Run the application in the same PowerShell session where the three database environment variables have been set.

## API documentation
When the application is running:
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- API base URL: `http://localhost:8080`

## API resource groups
The API includes controller groups for:
- `/api/users` — registration, login, and user/profile operations
- `/api/products` — product listing, details, search, pagination, and protected management operations
- `/api/categories` — category listing, details, and protected management operations
- `/api/cart` — cart operations
- `/api/wishlist` — wishlist operations
- `/api/orders` — order operations
- `/api/reviews` — product review operations

Use Swagger UI as the authoritative reference for exact request bodies, parameters, response schemas, and endpoint methods.

## Security notes
- Registration and login are public.
- Product and category GET endpoints are public.
- Product/category create, update, and delete operations require `ADMIN` or `STAFF`.
- User-specific operations require authentication; ownership checks are enforced for protected user resources.
- Do not remove authorization checks to make a request return HTTP 200.
- Login uses a server session. Frontend requests that need the authenticated session must send credentials/cookies and use a compatible CORS origin.

## Frontend integration
Configured CORS origins:
- `http://localhost:3000`
- `http://localhost:5173`
- `http://localhost:4200`

Allowed methods include GET, POST, PUT, PATCH, DELETE, and OPTIONS. Credentials are enabled. If the frontend uses a different origin, update the CORS allow-list deliberately rather than using a wildcard with credentials.

Base URL for local frontend integration:
`http://localhost:8080`

## Tests and build verification
The backend build was verified with:

```powershell
.\mvnw.cmd clean package
```

Latest reported result:
- `BUILD SUCCESS`
- Tests run: 1
- Failures: 0
- Errors: 0
- Skipped: 0
- Executable JAR created at `target/arm-0.0.1-SNAPSHOT.jar`

The single automated test currently verifies that the Spring application context loads. API behavior was also manually exercised through Swagger during development; do not describe all API operations as automated tests.

## Notes / known warnings
- The build succeeds despite a MongoDB connection-refused message when no MongoDB service is running locally (`localhost:27017`). This does not mean MongoDB-backed functionality has been verified. Coordinate MongoDB configuration with the teammate responsible for NoSQL/cloud.
- SpringDoc may print informational warnings that Swagger endpoints are enabled by default.
- Mockito/Byte Buddy may print Java-agent warnings during tests; these did not fail the build.

## Handover checklist
- [ ] Share the backend source project/repository with the team.
- [ ] Share Neon connection settings securely (never commit the password).
- [ ] Confirm each teammate has the required environment variables configured locally.
- [ ] Share the Swagger UI URL while the backend is running.
- [ ] Frontend teammate confirms the frontend origin is in the CORS allow-list.
- [ ] NoSQL/cloud teammate configures the intended MongoDB connection if needed.
- [ ] Before deployment, review production secrets, CORS origins, Swagger exposure, and database schema migration strategy.
