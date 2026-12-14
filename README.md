# HoReCa Inventory Management System

Multi-tenant inventory backend for cafes, restaurants, coffee shops, bakeries and other small
hospitality businesses. It tracks stock automatically: every sale deducts the ingredients of the
sold recipes, every change is written to an audit ledger, and managers are notified in the app when
a product reaches its minimum threshold.

> Example: a Latte needs 18 g coffee beans, 200 ml milk and 5 g sugar. Recording the sale of one
> Latte removes exactly those amounts from stock. If beans fall to or below the configured minimum,
> a `LOW_STOCK` notification is created once, until stock is restored and drops again.

## Features

- **Multi-tenancy**: users can create businesses and belong to several; roles `MANAGER` / `EMPLOYEE`; every resource carries a `business_id` and is checked at service level.
- **Auth**: registration, login, BCrypt password hashing, stateless JWT, JSON `401` / `403` responses.
- **Products and inventory**: per-business catalog, stock in the product's base unit, exact unit conversion (`g`/`kg`, `ml`/`L`, `pcs`), thresholds, low-stock listing.
- **Recipes**: ingredients referencing the business's own inventory, validated units; recipes with sales history are archived instead of deleted.
- **Sales**: multi-recipe sales, all-or-nothing ingredient deduction, pessimistic locking, no overselling.
- **Stock ledger**: every change is an immutable `stock_movement` (`INITIAL_STOCK`, `PURCHASE`, `SALE`, `MANUAL_ADJUSTMENT`, `WASTE`, `RETURN`) with previous/new quantity, reference and author.
- **Notifications** (in-app only): `LOW_STOCK`, `OUT_OF_STOCK`, `STOCK_RESTORED`, persisted in PostgreSQL, deduplicated, list / unread count / mark read, plus a real-time **Server-Sent Events** stream.
- **Suppliers**: contact info and product associations.
- **Reports**: inventory overview, low / out of stock, most consumed, consumption over a date range, sales summary, movement history.
- **Operations**: Actuator health, Swagger UI, Liquibase migrations, Docker Compose, GitHub Actions.

## Architecture

Modular monolith, one Spring Boot application, packages by module under `com.inventory.management`:
`common`, `config`, `security`, `auth`, `user`, `business`, `product`, `inventory`, `recipe`, `sales`,
`notification`, `supplier`, `reporting`. Each module has controller, service, repository, entity, DTOs
and mapper. Controllers contain no business logic. See [docs/architecture.md](docs/architecture.md).

## Technology stack

Java 21, Spring Boot 3.5, Gradle, Spring Web / Data JPA / Security / Validation / Actuator,
JWT (jjwt), PostgreSQL 16, Liquibase, Springdoc OpenAPI, JUnit 5, Mockito, Testcontainers, Docker,
GitHub Actions.

Redis is intentionally **not** used: nothing in the MVP needs a cache or shared ephemeral state,
and stock correctness relies on PostgreSQL row locks. See *Known limitations* for SSE scaling.

## Database design

Tables: `users`, `business`, `business_membership`, `product`, `inventory`, `recipe`, `recipe_item`,
`sale`, `sale_item`, `stock_movement`, `notification`, `supplier`, `product_supplier`.
Details in [docs/database-design.md](docs/database-design.md).

## Prerequisites

- JDK 21
- Docker (for Docker Compose and for Testcontainers-based tests)

## Quick start

Prerequisites: Docker running, and JDK 21 only if you start the app with Gradle.

**Option A, everything in Docker (no setup, no `.env` needed):**

```bash
docker compose up --build
```

**Option B, run the app with Gradle (or from your IDE):**

```bash
./gradlew bootRun
```

`bootRun` starts a PostgreSQL container from `compose.dev.yaml` by itself (Spring Boot Docker Compose
support), connects to it, and stops it again when the app stops. Running `InventoryManagementApplication`
from IntelliJ works the same way: just keep Docker Desktop running (and open the project at its root folder). The database uses a random host port, so
a PostgreSQL already running on 5432 does not interfere. Data survives restarts in a Docker volume.

Either way the API is on <http://localhost:8080> and Swagger UI on <http://localhost:8080/swagger-ui.html>.
The schema is created by Liquibase on startup. Check it with `curl http://localhost:8080/actuator/health`.

Running the jar elsewhere (not through Gradle or an IDE)? Set `SPRING_DOCKER_COMPOSE_ENABLED=false` and provide
`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; the Docker image already does this.

Port 8080 busy? `APP_PORT=8081 docker compose up --build` or `SERVER_PORT=8081 ./gradlew bootRun`.

To stop: `Ctrl+C` for `bootRun`; `docker compose down` for Docker (add `-v` to also delete the database volume).

### Defaults and overrides

The built-in database password and JWT secret are **for local development only**. To override them, copy
`.env.example` to `.env` (git-ignored) and edit it; `docker compose` reads it automatically. Never reuse
the defaults on a shared or deployed environment.

### Postman

Import `docs/postman/HoReCa-Inventory.postman_collection.json` (Postman, File, Import). It contains the full
flow in order: register, business, products, inventory, recipe, sales with automatic deduction,
low-stock notification, suppliers, reports and tenant isolation checks. It keeps its state in collection
variables, so no environment is needed. Start the API first, then run the collection with the Runner.

## Environment variables

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/inventory` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `inventory` / `inventory` | Database credentials |
| `DB_PORT` | `55432` | Host port of the compose database (bound to 127.0.0.1) |
| `APP_PORT` | `8080` | Host port of the app in `docker compose` |
| `SAMPLE_DATA_ENABLED` | `false` | Development only: enables `POST /api/v1/dev/businesses/{id}/sample-sales` |
| `SWAGGER_ENABLED` | `true` | Set `false` to disable Swagger UI and `/v3/api-docs` in production |
| `JWT_SECRET` | development placeholder (compose and `application.yml`) | HMAC key, **at least 32 characters**; always override outside local development |
| `JWT_EXPIRATION` | `PT1H` | Access token lifetime (ISO-8601 duration) |
| `SERVER_PORT` | `8080` | HTTP port |
| `SCHEDULING_ENABLED` | `true` | Enables the SSE heartbeat job |

Secrets are never committed; `.env` is git-ignored and `.env.example` contains placeholders only.

## Data for forecasting (AI insights)

The AI service reads existing endpoints with the logged-in user's bearer token:

| Need | Where |
|---|---|
| When stock tracking started | `trackedSince` on every inventory item (`GET /inventory`, `/inventory/{id}`, reports) |
| Daily consumption | `GET /reports/consumption/{inventoryId}?from=&to=` (`daily`: days without sales are simply absent, i.e. zero) |
| Days the item was out of stock | `outOfStockDays` in the same response: every day on which stock was 0 at any moment, derived from the stock ledger |
| Which day a sale belongs to | the business `timeZone` (also returned in the report as `timeZone`) |

**Day boundary (decision).** Timestamps are stored in UTC, but every "day" in reports is a calendar day in the
**business's own time zone**. Each business has a `timeZone` (IANA id, default `Asia/Baku`, UTC+4); set it when creating a
business or with `PUT /businesses/{id}`. `from`/`to` query parameters, daily consumption, sales summary, sales history,
movement history and `outOfStockDays` all use it, so a trading day is never split at 04:00 local time. Changing the zone
changes how history is grouped, not the stored data.

### Sample data for development

To test forecasting you need months of history, but the sales API always records "now". For development there is an
**off-by-default** tool that creates back-dated sample sales:

```bash
SAMPLE_DATA_ENABLED=true ./gradlew bootRun        # or SAMPLE_DATA_ENABLED=true docker compose up --build
```

Create a business with products, inventory and recipes (for example by running the Postman collection up to the recipes), then:

```bash
curl -X POST http://localhost:8080/api/v1/dev/businesses/1/sample-sales \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"days": 90, "seed": 42}'
```

It goes through the real sale and stock code (weekday pattern, slow trend, noise, demand spikes, restocking and a few
simulated stock-outs), then back-dates everything to the previous `days` days (ending yesterday, in the business time zone).
Rows are clearly marked: `sample: true` on sales and stock movements in the API, plus a `SAMPLE` note. Rules: manager only; only
for a business with no sales and no stock movements other than initial stock; alerts raised while generating are discarded;
the same `seed` gives the same data. The endpoint does not exist unless `SAMPLE_DATA_ENABLED=true`; never enable it in production.

## Running tests

```bash
./gradlew test              # unit tests, no Docker needed
./gradlew integrationTest   # Testcontainers + PostgreSQL, Docker required
./gradlew check             # both
```

Integration tests start a real PostgreSQL container and build the schema from the Liquibase
migrations, so they also verify migrations from a clean database.

## Swagger / OpenAPI

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

Use **Authorize** with the token returned by register / login.

## API examples

```bash
BASE=http://localhost:8080/api/v1

# register (returns accessToken)
curl -s -X POST $BASE/auth/register -H 'Content-Type: application/json' \
  -d '{"email":"owner@example.com","password":"S3cure-password","fullName":"Owner"}'

TOKEN=...   # accessToken from the response
AUTH="Authorization: Bearer $TOKEN"

# create a business (caller becomes MANAGER)
curl -s -X POST $BASE/businesses -H "$AUTH" -H 'Content-Type: application/json' -d '{"name":"Coffee Shop"}'

# product + inventory (1000 g beans, alert at or below 500 g)
curl -s -X POST $BASE/businesses/1/products -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"name":"Coffee Beans","baseUnit":"g"}'
curl -s -X POST $BASE/businesses/1/inventory -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"productId":1,"initialQuantity":"1000","minimumStockThreshold":"500"}'

# recipe: 18 g beans per Latte
curl -s -X POST $BASE/businesses/1/recipes -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"name":"Latte","sellingPrice":"4.50","ingredients":[{"inventoryId":1,"quantity":"18","unit":"g"}]}'

# sell 2 lattes: stock is deducted atomically
curl -s -X POST $BASE/businesses/1/sales -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"items":[{"recipeId":1,"quantity":2}]}'

# notifications
curl -s $BASE/businesses/1/notifications -H "$AUTH"
curl -s $BASE/businesses/1/notifications/unread-count -H "$AUTH"
```

Full endpoint list: [docs/api-documentation.md](docs/api-documentation.md).

## Example notification flow

1. Beans: 540 g, minimum 500 g, status `IN_STOCK`.
2. An employee records a sale needing 54 g, leaving 486 g.
3. In the same transaction the ledger writes a `SALE` movement, the status becomes `LOW_STOCK`, and a `LOW_STOCK` notification is saved:
   `Remaining stock: 486 g / Minimum required: 500 g / Please restock this product.`
4. After commit the notification is pushed to connected clients on `GET /businesses/{id}/notifications/stream` (SSE).
5. Further sales while stock stays low create **no** new alert. After a purchase lifts stock above the minimum a `STOCK_RESTORED` notification is created; dropping low again produces a new `LOW_STOCK` alert.

If the sale fails (for example insufficient milk), everything rolls back, including notifications.

## Git workflow

`main` is always buildable. Work is done on feature branches
(`feature/project-setup`, `feature/authentication`, `feature/inventory-management`,
`feature/recipe-management`, `feature/sales`, `feature/notifications`,
`feature/suppliers-reporting`, `feature/docker-cicd`) with conventional commit messages
(`feat:`, `fix:`, `test:`, `docs:`, `chore:`), merged into `main` with merge commits.

## Known limitations

- Notifications are in-app only (list API and SSE); there is no email, push or chat integration.
- SSE subscriptions are held in memory; with several application instances a client only receives live events produced by the instance it is connected to. Persisted notifications are always complete.
- Users join a business only when a manager adds an already registered user by email (no invitation emails).
- Quantities are stored with 4 decimal places; conversions needing more precision are rejected instead of rounded.
- Sales are not editable or refundable in the MVP; corrections go through stock movements (`RETURN`, `MANUAL_ADJUSTMENT`).
- JWT access tokens only; no refresh tokens or token revocation (membership changes do take effect immediately because roles are read per request).
- No purchasing workflow; suppliers are reference data.
- Reports use calendar days in the business time zone (default `Asia/Baku`); timestamps are stored in UTC.

## Future improvements

Refresh tokens, email/push notification channels, purchase orders against suppliers, sale
cancellation with automatic returns, Redis-backed pub/sub for multi-instance SSE, per-recipe cost
and margin reports, CSV export, rate limiting.
