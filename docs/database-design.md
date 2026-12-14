# Database design

PostgreSQL 16, managed by Liquibase (`src/main/resources/db/changelog`). Changelog files:

| File | Content |
|---|---|
| `001-users-and-businesses.sql` | `users`, `business`, `business_membership` |
| `002-products-and-inventory.sql` | `product`, `inventory`, `stock_movement` |
| `003-recipes.sql` | `recipe`, `recipe_item` |
| `004-sales.sql` | `sale`, `sale_item` |
| `005-notifications.sql` | `notification` |
| `006-suppliers.sql` | `supplier`, `product_supplier` |
| `007-ai-insights-support.sql` | `business.time_zone`, `sale.sample`, `stock_movement.sample` |

## Relationships

```
users ──< business_membership >── business
business ──< product ──< inventory (unique per business+product)
inventory ──< stock_movement
business ──< recipe ──< recipe_item >── inventory
business ──< sale ──< sale_item >── recipe
business ──< notification >── inventory
business ──< supplier >──< product   (via product_supplier)
```

## Tables

**users**: `id`, `email` (unique, stored lowercase, check constraint), `password_hash` (BCrypt), `full_name`, `created_at`, `updated_at`.

**business**: `id`, `name`, `description`, `time_zone` (IANA id, default `Asia/Baku`; decides where a reporting day starts), `created_by` → users, timestamps.

**business_membership**: `business_id`, `user_id`, `role` (`MANAGER`/`EMPLOYEE`, check constraint), unique `(business_id, user_id)`, index on `user_id`.

**product**: `business_id`, `name`, `description`, `category`, `base_unit`, timestamps. Unique `(business_id, lower(name))`.

**inventory**: `business_id`, `product_id`, `current_quantity numeric(19,4)`, `minimum_stock_threshold`, `unit`, `alert_state` (`IN_STOCK`/`LOW_STOCK`/`OUT_OF_STOCK`), timestamps. Unique `(business_id, product_id)`. Check constraints: quantity and threshold are never negative.

**stock_movement** (append-only ledger): `business_id`, `inventory_id`, `movement_type`, `quantity` (signed), `previous_quantity`, `new_quantity`, `reference_id` (for sales: the sale id), `note`, `sample` (same meaning as on sale), `created_by` (nullable, `on delete set null`), `created_at`. Check: `new_quantity = previous_quantity + quantity`. Indexes on `(business_id, created_at)`, `(business_id, movement_type, created_at)`, `(inventory_id, created_at)` and a partial index on `reference_id`.

**recipe**: `business_id`, `name`, `description`, `selling_price`, `active`, timestamps. Unique `(business_id, lower(name))`.

**recipe_item**: `recipe_id` (cascade), `inventory_id`, `quantity > 0`, `unit`. Unique `(recipe_id, inventory_id)`.

**sale**: `business_id`, `sold_by`, `total_amount`, `note`, `sample` (true only for rows made by the development sample data tool), `created_at`. Index `(business_id, created_at)`.

**sale_item**: `sale_id` (cascade), `recipe_id`, `recipe_name` and `unit_price` (snapshot at sale time), `quantity > 0`, `line_total`.

**notification**: `business_id`, `inventory_id`, `type` (`LOW_STOCK`/`OUT_OF_STOCK`/`STOCK_RESTORED`), `title`, `message`, `is_read`, `created_at`. Indexes on `(business_id, created_at desc)` and a partial index for unread rows.

**supplier**: `business_id`, `name`, `contact_person`, `email`, `phone`, `address`, `notes`, timestamps. Unique `(business_id, lower(name))`.

**product_supplier**: composite primary key `(product_id, supplier_id)`.

## Design decisions

- **Tenant column everywhere**: every business-owned table carries `business_id`; queries filter on it.
- **Ledger over balance**: `current_quantity` is a cache of the latest `new_quantity`; history and consumption reports read `stock_movement`, never rely on the current balance.
- **History preservation**: products with inventory cannot be deleted; recipes referenced by sales are deactivated; sale items snapshot name and price.
- **Cascade**: deleting a business removes its data (`on delete cascade`); user deletion does not erase audit authorship (`on delete set null`).
- **Money and quantity types**: `numeric` only, never floating point.
- **No `ddl-auto`**: Hibernate validates the schema, Liquibase owns every change.
