# ARM Watches Shop — Backend

Spring Boot REST API and relational data layer (PostgreSQL) of the ARM Watches Shop, an online
watch store with three roles: **ADMIN**, **STAFF** and **CUSTOMER**.

## Technology

| Concern | Choice |
|---|---|
| Language / runtime | Java 21 |
| Framework | Spring Boot 4.2 (Web MVC, Security, Data JPA, Validation, Mail, Actuator) |
| Relational database | PostgreSQL (Neon) through Hibernate / Spring Data JPA |
| API documentation | springdoc-openapi (Swagger UI) |
| Build | Maven (wrapper included) |
| Tests | JUnit 5, Mockito, Spring MockMvc, H2 in-memory database |

## Project structure

```
src/main/java/com/armshop/arm
├── config/          security, CORS, async, OpenAPI configuration
├── controller/      REST endpoints (routing only, no business logic)
├── dto/             request/response objects (entities are never exposed directly)
├── service/         business logic (orders, products, users, dashboard, ...)
│   └── pricing/     checkout pricing engine (coupons, shipping zones, tax)
├── repository/      Spring Data JPA repositories (data access)
├── model/           JPA entities
├── middleware/      servlet filters: request logging, login rate limit, account sync
├── security/        ownership checks, current user, JSON 401/403 handlers
├── integration/     external services
│   ├── currency/       exchange rates (inbound)
│   └── notification/   ntfy push + SMTP e-mail (outbound)
├── event/           domain events (order placed, status changed, low stock, ...)
├── exception/       error types and the global error handler
├── validation/      custom Bean Validation constraint (@OneOf)
├── importer/        CSV parser for bulk product import
└── common/          pagination helpers
```

## Request lifecycle

1. The request enters the Spring Security filter chain:
   `RequestLoggingFilter` (request ID + timing) → CORS → `LoginRateLimitFilter` (login only)
   → session security context → `AccountSyncFilter` (role/account sync with the database)
   → URL authorization rules.
2. `DispatcherServlet` routes it to a controller method (path variables, query parameters and a
   validated `@RequestBody` are bound; `@PreAuthorize` checks roles and ownership).
3. The controller calls a service; the service runs the business rules inside a transaction and
   uses repositories to read/write PostgreSQL.
4. The service maps entities to DTOs; the controller returns them with a suitable status code
   (200, 201, 204). Any exception is turned into one JSON error format by `GlobalExceptionHandler`.
5. After the transaction commits, domain events trigger notifications in the background.

## Running locally

1. Create the environment variables listed in `.env.example` (at least the three
   `SPRING_DATASOURCE_*` values).
2. Run:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html`

The tests use an in-memory H2 database and never connect to Neon.

The first administrator is created by registering normally and then running, once, in the Neon
SQL editor: `UPDATE users SET role = 'ADMIN' WHERE email = '...';`.
After that, administrators manage roles through `PATCH /api/users/{id}/role`.

## Main features (backend)

- **Authentication** with a session cookie; registration always creates a CUSTOMER.
- **Authorization on the server**: URL rules + `@PreAuthorize`; customers can only reach their own
  profile, cart, wishlist, orders and reviews. Role changes apply immediately.
- **Catalogue**: products and categories CRUD; customers only see active products.
- **Search, filters, sorting, pagination**: products (keyword, category, status, price range),
  orders (status, customer, keyword, date range), users (keyword, role), reviews (minimum rating).
- **Checkout business process**: cart → quote (subtotal, coupon, shipping by zone with free
  shipping threshold, tax) → order with stored price breakdown and invoice number → stock
  decrease with row locks → status workflow (PENDING → CONFIRMED → SHIPPED → DELIVERED, or
  CANCELLED) → cancellation returns stock exactly once.
- **Bulk operations** (ADMIN/STAFF): activate/deactivate many products, percentage price change
  with preview (`dryRun`), CSV import with validation report and all-or-nothing save
  (sample: `docs/sample-products.csv`).
- **Coupons** CRUD (ADMIN/STAFF).
- **Dashboard**: revenue, orders by status, average order value, low stock, top products,
  daily sales; plus a personal summary for every user.
- **User preferences**: language (used in e-mails), theme, currency (prices are converted for
  display), e-mail notifications (controls whether e-mails are sent).

## External services

| Direction | Service | Use |
|---|---|---|
| Inbound | ExchangeRate-API (`open.er-api.com`, no key) | Live exchange rates; prices, carts, quotes and invoices are shown in the user's preferred currency. Cached, with fallback to the base currency. |
| Outbound | ntfy (`ntfy.sh`, no account) | Push notifications to staff for new orders and low stock. Set `NTFY_TOPIC`. |
| Outbound (optional) | SMTP e-mail | Order confirmation and status e-mails to customers who enabled e-mail notifications. Set `MAIL_ENABLED=true` and `SPRING_MAIL_*`. |

Notifications are sent after the database transaction commits and on a background thread, so a
slow or failing service never blocks or rolls back an order.

## Integration points for other modules

Services publish Spring application events (`com.armshop.arm.event`):
`OrderPlacedEvent`, `OrderStatusChangedEvent`, `LowStockEvent`, `ProductsChangedEvent`,
`UserRegisteredEvent`. Another module (for example an audit log in a document database) can
consume them with `@EventListener` / `@TransactionalEventListener` without changing these services.

## API overview

See [`docs/API.md`](docs/API.md) for the endpoint list, or Swagger UI for request/response schemas.

Error responses always look like:

```json
{
  "timestamp": "2026-12-17T10:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "messages": { "price": "Price must be greater than zero" },
  "path": "/api/products",
  "requestId": "6f1c..."
}
```

## Database

Tables: `users`, `categories`, `products`, `carts`, `cart_items`, `wishlists`, `wishlist_items`,
`reviews`, `orders`, `order_items`, `order_status_history`, `coupons`.
Schema changes of this version are additive only — see `docs/database-changes.sql`.

## Deployment (Docker, e.g. Render)

The included `Dockerfile` builds and runs the application. On the hosting platform, set the
environment variables from `.env.example` (including the exact frontend origin in
`CORS_ALLOWED_ORIGINS`). The server listens on `$PORT` when provided.

## Security notes

- Passwords are stored with BCrypt (8–72 characters).
- Login attempts are rate-limited per client IP.
- CSRF protection is disabled because the API is consumed cross-origin with credentials limited
  to the configured origins; review this before a public production launch.
- Never commit real credentials; use environment variables.
