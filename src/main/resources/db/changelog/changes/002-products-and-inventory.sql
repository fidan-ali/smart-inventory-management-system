--liquibase formatted sql

--changeset horeca:002-product
create table product (
    id          bigserial primary key,
    business_id bigint       not null references business (id) on delete cascade,
    name        varchar(150) not null,
    description varchar(1000),
    category    varchar(100),
    base_unit   varchar(10)  not null,
    created_at  timestamptz  not null,
    updated_at  timestamptz  not null,
    constraint ck_product_base_unit check (base_unit in ('G', 'KG', 'ML', 'L', 'PCS'))
);

create unique index ux_product_business_name on product (business_id, lower(name));
create index ix_product_business_category on product (business_id, category);

--changeset horeca:002-inventory
create table inventory (
    id                      bigserial primary key,
    business_id             bigint         not null references business (id) on delete cascade,
    product_id              bigint         not null references product (id),
    current_quantity        numeric(19, 4) not null,
    minimum_stock_threshold numeric(19, 4) not null,
    unit                    varchar(10)    not null,
    alert_state             varchar(20)    not null,
    created_at              timestamptz    not null,
    updated_at              timestamptz    not null,
    constraint uq_inventory_business_product unique (business_id, product_id),
    -- defence in depth: the application never lets stock go negative, the database enforces it too
    constraint ck_inventory_quantity_non_negative check (current_quantity >= 0),
    constraint ck_inventory_threshold_non_negative check (minimum_stock_threshold >= 0),
    constraint ck_inventory_unit check (unit in ('G', 'KG', 'ML', 'L', 'PCS')),
    constraint ck_inventory_alert_state check (alert_state in ('IN_STOCK', 'LOW_STOCK', 'OUT_OF_STOCK'))
);

create index ix_inventory_product on inventory (product_id);

--changeset horeca:002-stock-movement
create table stock_movement (
    id                bigserial primary key,
    business_id       bigint         not null references business (id) on delete cascade,
    inventory_id      bigint         not null references inventory (id) on delete cascade,
    movement_type     varchar(30)    not null,
    quantity          numeric(19, 4) not null,
    previous_quantity numeric(19, 4) not null,
    new_quantity      numeric(19, 4) not null,
    reference_id      bigint,
    note              varchar(500),
    created_by        bigint         references users (id) on delete set null,
    created_at        timestamptz    not null,
    constraint ck_movement_type check (movement_type in
        ('INITIAL_STOCK', 'PURCHASE', 'SALE', 'MANUAL_ADJUSTMENT', 'WASTE', 'RETURN')),
    constraint ck_movement_balance check (new_quantity = previous_quantity + quantity)
);

create index ix_movement_business_created on stock_movement (business_id, created_at);
create index ix_movement_business_type_created on stock_movement (business_id, movement_type, created_at);
create index ix_movement_inventory_created on stock_movement (inventory_id, created_at);
create index ix_movement_reference on stock_movement (reference_id) where reference_id is not null;
