# ARM Watches Shop — API reference

Base URL: `http://localhost:8080` (local). All bodies are JSON unless stated.
Authentication: `POST /api/users/login` sets a `JSESSIONID` cookie; send it with every later
request (`credentials: 'include'` / `withCredentials: true`).

Legend — **Public**: no login. **Owner**: the user in the path (or an ADMIN).
**Order owner**: the customer who placed the order, or STAFF/ADMIN.

Optional `currency` query parameter (`USD`, `ILS`, `JOD`, `EUR`) on catalogue, cart, quote,
invoice and dashboard endpoints; without it, the signed-in user's preferred currency is used.
Responses then contain both the stored `price` and the converted `displayPrice`/`displayCurrency`.

## Users — `/api/users`

| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/register` | Public | `{fullName, email, password, phone?, preferredLanguage?, preferredTheme?, preferredCurrency?}` → 201 |
| POST | `/login` | Public | `{email, password}` → user profile; 401 on wrong credentials; 429 when rate-limited |
| POST | `/logout` | Public | Ends the session |
| GET | `/me` | Logged in | Current user's profile |
| GET | `/` | ADMIN | All users |
| GET | `/page` | ADMIN | `keyword, role, page, size, sortBy (id, fullName, email, role, createdAt), direction` |
| GET | `/{id}` | Owner | |
| PUT | `/{id}` | Owner | Partial update: `fullName, phone, password + currentPassword, preferredLanguage (ar/en), preferredTheme (light/dark), preferredCurrency, emailNotifications` |
| PATCH | `/{id}/role` | ADMIN | `{role: ADMIN/STAFF/CUSTOMER}`; cannot change own role or remove the last admin |
| DELETE | `/{id}` | ADMIN | Users with orders cannot be deleted (409) |

## Products — `/api/products`

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/` | Public | Customers get active products only; staff get all |
| GET | `/active` | Public | |
| GET | `/page` | Public | `keyword, categoryId, active (staff only), minPrice, maxPrice, page, size, sortBy (id, name, price, stockQuantity, createdAt), direction` |
| GET | `/{id}` | Public | Inactive products → 404 for customers |
| GET | `/category/{categoryId}` | Public | |
| GET | `/search?name=` | Public | |
| POST | `/` | ADMIN, STAFF | `{name, description?, price, stockQuantity, imageUrl?, active?, categoryId}` → 201 (`category: {id}` also accepted) |
| PUT | `/{id}` | ADMIN, STAFF | Same body |
| DELETE | `/{id}` | ADMIN, STAFF | 204; products that appear in orders → 409 (deactivate instead) |
| PUT | `/bulk/status` | ADMIN, STAFF | `{productIds: [..], active: true/false}` (max 200) → `{updatedCount, active}` |
| PUT | `/bulk/price` | ADMIN, STAFF | `{productIds: [..] OR categoryId, percentage (-90..200), dryRun}`; dryRun defaults to **true** (preview) — send `false` to apply |
| POST | `/import` | ADMIN, STAFF | multipart `file` (.csv) + `dryRun` (default true). Returns row errors; saves only when every row is valid |

## Categories — `/api/categories`

| Method | Path | Access |
|---|---|---|
| GET | `/`, `/{id}` | Public |
| POST / PUT `/{id}` / DELETE `/{id}` | ADMIN, STAFF (`{name, description?}`; delete → 409 if it has products) |

## Cart — `/api/cart/{userId}` (Owner)

| Method | Path | Notes |
|---|---|---|
| GET | `/{userId}` | Items with product summary and line total |
| GET | `/{userId}/summary` | Items + item count + subtotal (+ converted subtotal) |
| POST | `/{userId}/add?productId=&quantity=` | 201 |
| PUT | `/{userId}/items/{cartItemId}?quantity=` | |
| DELETE | `/{userId}/items/{cartItemId}` | |
| DELETE | `/{userId}/clear` | |

## Wishlist — `/api/wishlist/{userId}` (Owner)

`GET /{userId}`, `POST /{userId}/add/{productId}` (201), `DELETE /{userId}/items/{itemId}`, `DELETE /{userId}/clear`.

## Orders — `/api/orders`

| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/{userId}/quote` | Owner | `{shippingZone?, couponCode?}` → price breakdown, nothing saved |
| POST | `/{userId}` | Owner | `{shippingAddress, phone?, shippingZone?, couponCode?}` → 201 order |
| GET | `/user/{userId}` | Owner | Customer's orders (newest first) |
| GET | `/user/{userId}/page` | Owner | `status, page, size, sortBy, direction` |
| GET | `/{orderId}` | Order owner | Order with items |
| GET | `/{orderId}/items` | Order owner | |
| GET | `/{orderId}/history` | Order owner | Status changes |
| GET | `/{orderId}/invoice` | Order owner | Invoice (stored price breakdown) |
| POST | `/{orderId}/cancel` | Order owner | Customers: PENDING only. Staff: PENDING/CONFIRMED. Returns stock |
| GET | `/` | ADMIN, STAFF | All orders |
| GET | `/page` | ADMIN, STAFF | `status, userId, keyword (name/email/invoice), from, to (yyyy-MM-dd), page, size, sortBy (id, createdAt, totalAmount, status), direction` |
| GET | `/status/{status}` | ADMIN, STAFF | |
| PUT | `/{orderId}/status` | ADMIN, STAFF | `{status}`; allowed: PENDING→CONFIRMED/CANCELLED, CONFIRMED→SHIPPED/CANCELLED, SHIPPED→DELIVERED |

Shipping zones: `GAZA, NORTH_GAZA, DEIR_AL_BALAH, KHAN_YUNIS, RAFAH` (default from configuration).

## Coupons — `/api/coupons` (ADMIN, STAFF)

CRUD: `{code, description?, discountType (PERCENTAGE/FIXED_AMOUNT), discountValue, minOrderAmount?, maxUses?, expiresAt?, active?}`.

## Reviews — `/api/reviews`

| Method | Path | Access |
|---|---|---|
| POST | `/?userId=&productId=&rating=&comment=` | Owner (201) |
| GET | `/product/{productId}` | Public |
| GET | `/product/{productId}/page?minRating=&sortBy=&direction=` | Public |
| GET | `/product/{productId}/summary` | Public (average + count) |
| GET | `/{reviewId}` | Public |
| PUT | `/{reviewId}?userId=&rating=&comment=` | Owner |
| DELETE | `/{reviewId}?userId=` | Owner, or STAFF/ADMIN (moderation) |

## Dashboard — `/api/dashboard`

| Method | Path | Access |
|---|---|---|
| GET | `/admin?days=30&lowStockThreshold=5&top=5` | ADMIN, STAFF |
| GET | `/me` | Logged in |

## Currency — `/api/currency` (Public)

`GET /rates` (live rates for supported currencies), `GET /convert?amount=&to=`.

## Status codes

200 OK · 201 Created · 204 No Content · 400 validation/business rule · 401 not logged in /
wrong credentials · 403 not allowed · 404 not found · 405 wrong method · 409 conflict
(stock, duplicates, invalid status change) · 429 too many login attempts · 500 unexpected error.
