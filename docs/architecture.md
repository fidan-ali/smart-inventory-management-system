# Architecture

## Style

A **modular monolith**: one deployable Spring Boot application, split into cohesive modules
(packages) with controller → service → repository layering. Microservices were deliberately not
introduced; the module boundaries make a later split possible.

```
com.inventory.management
├── common        errors, DTO helpers, units, date ranges, auditing base class
├── config        Clock, JPA auditing, scheduling, OpenAPI
├── security      JWT service/filter, Spring Security config, JSON 401/403
├── auth, user    registration, login, profile
├── business      businesses, memberships, tenant access guard
├── product       product catalog
├── inventory     stock, ledger, locking, movements
├── recipe        recipes and ingredient requirement calculation
├── sales         sales and automatic deduction
├── notification  alerts, read state, SSE stream
├── supplier      suppliers and product links
└── reporting     aggregate read models
```

## Multi-tenancy and authorization

- Row-level tenancy: every business-owned table has `business_id`, and repositories query by `(id, business_id)`.
- `BusinessAccessService.requireMember` / `requireManager` is called at the start of every service method. A non-member gets `403` whether or not the business exists, so ids cannot be probed.
- Roles are **not** stored in the JWT. They are read from `business_membership` on each request, so removing a user or changing a role takes effect immediately.
- Cross-tenant references (for example a recipe ingredient pointing to another business's inventory) are reported as `404`.
- Controllers only translate HTTP; they never contain business rules.

## Stock deduction and concurrency

`SaleService.recordSale` runs in a single transaction:

1. validate membership, recipes (exist, active, have ingredients) and quantities;
2. lock **all** involved inventory rows with `SELECT ... FOR UPDATE`, ordered by id (a stable order prevents deadlocks between concurrent multi-item sales);
3. refresh the locked entities so they reflect the latest committed quantities (otherwise an entity already in the persistence context could be stale);
4. compute total requirements per ingredient in each ingredient's stock unit and check **every** ingredient; any shortage aborts the sale with `409 INSUFFICIENT_STOCK` listing all shortages, before anything is changed;
5. insert the sale and its items;
6. deduct through `StockLedger`, which writes one `SALE` movement per ingredient and re-evaluates alert state.

`StockLedger` is the only code that changes `current_quantity`. Defence in depth: database check
constraints reject negative quantities and require `new_quantity = previous_quantity + quantity`
on every movement.

## Notifications

`StockLedger` publishes a `StockStatusChangedEvent` (Spring event, synchronous) **only when the
status changes** (`IN_STOCK`, `LOW_STOCK`, `OUT_OF_STOCK`). The last alerted status is stored on the
inventory row (`alert_state`) and modified under the same row lock, so concurrent transactions see
transitions one at a time and cannot create duplicate alerts.

`StockAlertListener` maps transitions to notifications via `StockAlertPolicy`:

| From → To | Notification |
|---|---|
| IN_STOCK → LOW_STOCK | LOW_STOCK |
| any → OUT_OF_STOCK | OUT_OF_STOCK |
| LOW/OUT → IN_STOCK | STOCK_RESTORED |
| OUT_OF_STOCK → LOW_STOCK | none (already alerted) |

The listener runs in the stock-changing transaction, so a rolled-back sale leaves no notification.
After commit, `NotificationStreamService` pushes the notification to SSE subscribers of that
business. SSE was chosen over WebSocket because traffic is one-directional and it reuses plain HTTP
and the existing bearer-token security.

Notifications are in-app only. No external messaging service is called, so a failure of an
external system can never affect a sale.

## Units

`MeasurementUnit` (`g`, `kg`, `ml`, `L`, `pcs`) belongs to a dimension (mass, volume, count).
`UnitConverter` uses `BigDecimal`, refuses cross-dimension conversion, and rejects results that
need more than 4 decimal places instead of silently rounding. Inventory is stored in the product's
base unit; request units are converted on the way in.

## Day boundary and forecasting data

Timestamps are stored as UTC instants. A reporting "day" is a calendar day in the business's own time zone
(`business.time_zone`, default `Asia/Baku`): `DateRange` converts inclusive `from`/`to` dates to a half-open instant range
using that zone, and daily aggregations group with `created_at AT TIME ZONE :zone`. This keeps a café in UTC+4 from
having its trading day split at 04:00 local time. `OutOfStockDaysCalculator` derives the days an item was out of stock
from the ledger (balance after each movement, valid until the next one), so forecasting can tell "no sales because zero
stock" from "no demand".

For development, `devtools.SampleSalesService` (only registered with `app.dev.sample-data.enabled=true`) generates
months of history through the real `SaleService`/`InventoryService` and then back-dates and flags the rows in one
transaction; creating in chronological order keeps time order and id order identical, so the ledger stays gap-free.

## Error handling

`GlobalExceptionHandler` and `JsonSecurityErrorHandler` produce one error shape
(`timestamp`, `status`, `error`, `code`, `message`, `path`, optional `violations` and `details`) for
validation, domain, security and unexpected errors. Internal exception messages are never exposed
for unexpected errors.

## Persistence

PostgreSQL with Liquibase (`db/changelog/changes/*.sql`, applied in filename order). Hibernate runs
with `ddl-auto: validate`. Quantities are `numeric(19,4)`; timestamps are `timestamptz` (UTC).
`open-in-view` is disabled and batch fetching is enabled to avoid N+1 queries; reports use
grouped queries.

## Testing strategy

- Unit tests (JUnit 5, Mockito): unit conversion, recipe requirement calculation, alert policy, JWT, sale service guard rails.
- Integration tests (Testcontainers PostgreSQL, full Spring context, MockMvc): authentication, security, tenant isolation, inventory rules, recipes, sale rollback, concurrent sales, notification deduplication (sequential and concurrent), suppliers, reports.
