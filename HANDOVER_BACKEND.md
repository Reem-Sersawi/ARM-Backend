# ARM Watches Shop — Backend Handover Notes

## What is being handed over
This handover covers the Backend + relational Database work:
- Spring Boot REST API
- PostgreSQL/Neon configuration through environment variables
- Spring Security authorization
- Swagger/OpenAPI documentation
- Maven build artifact

The frontend/PWA and cloud/NoSQL/deployment work remain with the respective teammates.

## Start-up instructions for teammates
1. Install a compatible JDK.
2. Open PowerShell in the project root.
3. Set the Neon PostgreSQL URL, username, and password as environment variables.
4. Run `.\mvnw.cmd clean package`.
5. Run `.\mvnw.cmd spring-boot:run` in the same shell.
6. Open `http://localhost:8080/swagger-ui/index.html`.

Do not share the database password in source files, README files, screenshots, or public repositories. Share it through a private channel only with teammates who need it.

## Frontend connection
Use `http://localhost:8080` as the local API base URL. The backend CORS allow-list currently includes localhost ports 3000, 5173, and 4200.

Because authentication uses a session, the frontend must preserve/send cookies for authenticated requests (for example, browser fetch requests with credentials enabled). The frontend and backend CORS settings must allow credentials and use an explicit origin.

## Authorization expectations
- Public: register, login, product GET routes, category GET routes, Swagger/OpenAPI routes.
- Restricted: product/category writes require ADMIN or STAFF.
- User-specific/cart/wishlist/order operations are subject to authentication and ownership/role rules.
- A `403 Forbidden` response on a protected write request can be expected when the caller is not authenticated or lacks the required role. It is not evidence that the controller is broken.

## Build verification evidence
The latest `clean package` output reported `BUILD SUCCESS`, with one test and zero failures/errors. The generated artifact path is:
`target/arm-0.0.1-SNAPSHOT.jar`

## Important limitations to communicate
- Only one automated context-load test is currently present. Manual API checks were performed during development, but they are not a substitute for a full automated integration test suite.
- MongoDB local connection was not available during the reported build. MongoDB setup/verification belongs with the NoSQL/cloud integration work.
- Confirm the current Neon database schema and production credentials before deployment.
