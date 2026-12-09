--liquibase formatted sql

--changeset horeca:003-recipe
create table recipe (
    id            bigserial primary key,
    business_id   bigint       not null references business (id) on delete cascade,
    name          varchar(150) not null,
    description   varchar(1000),
    selling_price numeric(19, 2),
    active        boolean      not null default true,
    created_at    timestamptz  not null,
    updated_at    timestamptz  not null,
    constraint ck_recipe_price_non_negative check (selling_price is null or selling_price >= 0)
);

create unique index ux_recipe_business_name on recipe (business_id, lower(name));

create table recipe_item (
    id           bigserial primary key,
    recipe_id    bigint         not null references recipe (id) on delete cascade,
    inventory_id bigint         not null references inventory (id),
    quantity     numeric(19, 4) not null,
    unit         varchar(10)    not null,
    constraint uq_recipe_item_recipe_inventory unique (recipe_id, inventory_id),
    constraint ck_recipe_item_quantity_positive check (quantity > 0),
    constraint ck_recipe_item_unit check (unit in ('G', 'KG', 'ML', 'L', 'PCS'))
);

create index ix_recipe_item_inventory on recipe_item (inventory_id);
