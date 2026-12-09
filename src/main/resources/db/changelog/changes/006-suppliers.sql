--liquibase formatted sql

--changeset horeca:006-supplier
create table supplier (
    id             bigserial primary key,
    business_id    bigint       not null references business (id) on delete cascade,
    name           varchar(150) not null,
    contact_person varchar(150),
    email          varchar(255),
    phone          varchar(50),
    address        varchar(500),
    notes          varchar(1000),
    created_at     timestamptz  not null,
    updated_at     timestamptz  not null
);

create unique index ux_supplier_business_name on supplier (business_id, lower(name));

create table product_supplier (
    product_id  bigint      not null references product (id) on delete cascade,
    supplier_id bigint      not null references supplier (id) on delete cascade,
    created_at  timestamptz not null default now(),
    primary key (product_id, supplier_id)
);

create index ix_product_supplier_supplier on product_supplier (supplier_id);
