--liquibase formatted sql

--changeset horeca:004-sale
create table sale (
    id           bigserial primary key,
    business_id  bigint      not null references business (id) on delete cascade,
    sold_by      bigint      references users (id) on delete set null,
    total_amount numeric(19, 2),
    note         varchar(500),
    created_at   timestamptz not null
);

create index ix_sale_business_created on sale (business_id, created_at);

create table sale_item (
    id          bigserial primary key,
    sale_id     bigint       not null references sale (id) on delete cascade,
    recipe_id   bigint       not null references recipe (id),
    recipe_name varchar(150) not null,
    quantity    integer      not null,
    unit_price  numeric(19, 2),
    line_total  numeric(19, 2),
    constraint ck_sale_item_quantity_positive check (quantity > 0)
);

create index ix_sale_item_sale on sale_item (sale_id);
create index ix_sale_item_recipe on sale_item (recipe_id);
