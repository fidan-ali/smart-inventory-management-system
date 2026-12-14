# API documentation

The authoritative, always up-to-date reference is the generated OpenAPI document:
Swagger UI at `/swagger-ui.html`, JSON at `/v3/api-docs`. This page summarises the endpoints.

All paths are prefixed with `/api/v1`. Except `/auth/**`, every endpoint requires
`Authorization: Bearer <token>`. `{b}` is the business id. **M** = MANAGER only; otherwise any member.

## Conventions

- JSON requests and responses; DTOs only, entities are never exposed.
- Pagination: `?page=0&size=20&sort=field,asc` (max size 200); paged responses have `content`, `page`, `size`, `totalElements`, `totalPages`.
- Dates: `from` / `to` are inclusive ISO dates (`2026-01-31`) interpreted in the **business's time zone**; default is the last 30 days; maximum 366 days.
- Units: `g`, `kg`, `ml`, `L`, `pcs` (case-insensitive).
- Error body:

```json
{
  "timestamp": "2026-12-09T10:00:00Z",
  "status": 409,
  "error": "Conflict",
  "code": "INSUFFICIENT_STOCK",
  "message": "Insufficient stock for 1 item(s)",
  "path": "/api/v1/businesses/1/sales",
  "details": [{"inventoryId": 1, "productName": "Sugar", "required": 15, "available": 10, "unit": "g"}]
}
```

| Status | Meaning |
|---|---|
| 400 | validation failed / malformed request (`violations` lists fields) |
| 401 | missing, invalid or expired token; wrong credentials |
| 403 | not a member of the business, or role too low |
| 404 | resource not found in this business |
| 409 | conflict (duplicate name, insufficient stock, protected delete) |
| 422 | business rule violated (incompatible units, last manager, empty recipe) |

## Authentication and users

| Method | Path | Description |
|---|---|---|
| POST | `/auth/register` | create account, returns token |
| POST | `/auth/login` | returns token |
| GET | `/users/me` | current profile |

## Businesses

| Method | Path | |
|---|---|---|
| POST | `/businesses` | create `{name, description?, timeZone?}`; caller becomes MANAGER; `timeZone` is an IANA id, default `Asia/Baku` |
| GET | `/businesses` | my businesses |
| GET | `/businesses/{b}` | details with my role |
| PUT | `/businesses/{b}` | **M** update `{name, description?, timeZone?}` |
| GET | `/businesses/{b}/members` | list members |
| POST | `/businesses/{b}/members` | **M** add registered user `{email, role}` |
| PATCH | `/businesses/{b}/members/{userId}` | **M** change role |
| DELETE | `/businesses/{b}/members/{userId}` | **M** remove (a business keeps at least one manager) |

## Products

| Method | Path | |
|---|---|---|
| POST | `/businesses/{b}/products` | **M** |
| GET | `/businesses/{b}/products?search=&category=` | paged |
| GET / PUT / DELETE | `/businesses/{b}/products/{id}` | PUT/DELETE **M**; delete only if never stocked |

## Inventory

| Method | Path | |
|---|---|---|
| POST | `/businesses/{b}/inventory` | **M** start tracking `{productId, initialQuantity, minimumStockThreshold, unit?}` |
| GET | `/businesses/{b}/inventory` | paged current stock; every item includes `trackedSince` (when tracking started) |
| GET | `/businesses/{b}/inventory/low-stock` | at or below threshold, including out of stock |
| GET | `/businesses/{b}/inventory/{id}` | one item |
| POST | `/businesses/{b}/inventory/{id}/stock-in` | `{quantity, unit?, movementType: PURCHASE\|RETURN\|MANUAL_ADJUSTMENT, note?}` (manual adjustment: **M**) |
| POST | `/businesses/{b}/inventory/{id}/stock-out` | `{..., movementType: WASTE\|MANUAL_ADJUSTMENT}`; 409 if stock would go negative |
| PUT | `/businesses/{b}/inventory/{id}/threshold` | **M** |
| GET | `/businesses/{b}/inventory/{id}/movements?type=&from=&to=` | stock history |

## Recipes

| Method | Path | |
|---|---|---|
| POST | `/businesses/{b}/recipes` | **M** with optional `ingredients[]` |
| GET | `/businesses/{b}/recipes?activeOnly=` | paged |
| GET / PUT / DELETE | `/businesses/{b}/recipes/{id}` | PUT/DELETE **M**; delete archives recipes with sales (`200 {"archived": true}`) |
| POST | `/businesses/{b}/recipes/{id}/ingredients` | **M** `{inventoryId, quantity, unit}` |
| PUT / DELETE | `/businesses/{b}/recipes/{id}/ingredients/{itemId}` | **M** |

## Sales

| Method | Path | |
|---|---|---|
| POST | `/businesses/{b}/sales` | `{items: [{recipeId, quantity}], note?}`; atomic deduction; response lists deductions and remaining stock |
| GET | `/businesses/{b}/sales?from=&to=` | sales history, paged |
| GET | `/businesses/{b}/sales/{id}` | with ingredient deductions |

## Notifications

| Method | Path | |
|---|---|---|
| GET | `/businesses/{b}/notifications?unreadOnly=` | paged, newest first |
| GET | `/businesses/{b}/notifications/unread-count` | `{"unread": n}` |
| PATCH | `/businesses/{b}/notifications/{id}/read` | mark one read |
| POST | `/businesses/{b}/notifications/read-all` | mark all read |
| GET | `/businesses/{b}/notifications/stream` | Server-Sent Events: `notification` events, keep-alive comments |

SSE needs the `Authorization` header, so browsers must use an EventSource polyfill or `fetch` streaming.

## Suppliers

| Method | Path | |
|---|---|---|
| POST | `/businesses/{b}/suppliers` | **M** |
| GET | `/businesses/{b}/suppliers` | paged |
| GET / PUT / DELETE | `/businesses/{b}/suppliers/{id}` | PUT/DELETE **M** |
| PUT / DELETE | `/businesses/{b}/suppliers/{id}/products/{productId}` | **M** link / unlink product |
| GET | `/businesses/{b}/products/{productId}/suppliers` | suppliers of a product |

## Reports

| Method | Path | |
|---|---|---|
| GET | `/businesses/{b}/reports/inventory-overview` | counts and all items |
| GET | `/businesses/{b}/reports/out-of-stock` | |
| GET | `/businesses/{b}/reports/most-consumed?from=&to=&limit=` | consumption by sales |
| GET | `/businesses/{b}/reports/consumption/{inventoryId}?from=&to=` | `{from, to, timeZone, totalConsumed, daily:[{date, consumed}], outOfStockDays:[date]}`: days without sales are absent from `daily`; `outOfStockDays` lists days on which stock was 0 at any moment |
| GET | `/businesses/{b}/reports/sales-summary?from=&to=` | count, items sold, revenue per day |
| GET | `/businesses/{b}/reports/stock-movements?type=&from=&to=` | business-wide ledger, paged |

Low-stock products: `GET /inventory/low-stock`. Sales history: `GET /sales`.

## Development only

| Method | Path | |
|---|---|---|
| POST | `/dev/businesses/{b}/sample-sales` | **M**, only when `SAMPLE_DATA_ENABLED=true` (otherwise 404). Body `{days?: 7..365 (default 90), seed?}`. Creates back-dated sales and stock movements marked `sample: true`; 409 if the business already has sales or non-initial stock movements; 422 without an active recipe |

Responses of sales and stock movements carry `sample` (false for real data).
