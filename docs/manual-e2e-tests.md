# Manual end-to-end test checklist

Run against the deployed (or local) backend through Swagger UI or the frontend.
Record the result (Pass/Fail) and a screenshot for the report.

| # | Scenario | Steps | Expected |
|---|---|---|---|
| 1 | Registration | POST /api/users/register with a new e-mail | 201, role CUSTOMER |
| 2 | Duplicate e-mail | Register the same e-mail again | 409 "Email already exists" |
| 3 | Login / logout | Login, call GET /api/users/me, logout, call it again | 200, then 401 |
| 4 | Wrong password | Login with a wrong password | 401 |
| 5 | Brute force | 11 wrong logins within a minute | 429 with Retry-After |
| 6 | Ownership | As customer A, GET /api/cart/{B's id} | 403 |
| 7 | Role change | Admin sets a STAFF user to CUSTOMER; that user calls GET /api/orders | 403 without logging out |
| 8 | Product CRUD | As STAFF create, update, delete a product | 201, 200, 204 |
| 9 | Validation | Create a product with empty name and negative price | 400 with field messages |
| 10 | Hidden products | Deactivate a product, open it as a visitor | 404; staff still sees it |
| 11 | Search & paging | GET /api/products/page?keyword=casio&minPrice=10&sortBy=price&direction=ASC&size=5 | Filtered, sorted page |
| 12 | Bulk status | PUT /api/products/bulk/status for 3 products | updatedCount 3 |
| 13 | Bulk price | PUT /api/products/bulk/price with -10 (dryRun omitted), then dryRun=false | Preview first, prices change only after confirmation |
| 14 | CSV import | Upload docs/sample-products.csv with dryRun=true, then false | Report, then products created |
| 15 | CSV errors | Upload a file with a bad price | Row number + message, nothing saved |
| 16 | Coupon | Create coupon SAVE10 (10%), quote with it | Discount applied |
| 17 | Checkout | Add to cart, quote, create order | 201, invoice number, stock decreased, cart empty |
| 18 | Out of stock | Add more than the available stock | 409 |
| 19 | Order workflow | Staff: PENDING → CONFIRMED → SHIPPED → DELIVERED; then try CANCELLED | Last step 409 |
| 20 | Cancellation | Customer cancels a PENDING order; cancel again | Stock restored once; second call 409 |
| 21 | Invoice | GET /api/orders/{id}/invoice?currency=ILS | Breakdown + converted total |
| 22 | Currency preference | Set preferredCurrency=JOD, list products | displayCurrency JOD |
| 23 | Notifications | Set NTFY_TOPIC, subscribe in the ntfy app, place an order | Push notification received |
| 24 | E-mail preference | emailNotifications=false, place an order (with SMTP configured) | No e-mail sent |
| 25 | Dashboard | GET /api/dashboard/admin as STAFF; as CUSTOMER | 200; 403 |
