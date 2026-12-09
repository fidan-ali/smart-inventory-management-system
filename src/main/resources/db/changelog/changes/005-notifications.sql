--liquibase formatted sql

--changeset horeca:005-notification
create table notification (
    id           bigserial primary key,
    business_id  bigint        not null references business (id) on delete cascade,
    inventory_id bigint        references inventory (id) on delete cascade,
    type         varchar(30)   not null,
    title        varchar(200)  not null,
    message      varchar(2000) not null,
    is_read      boolean       not null default false,
    created_at   timestamptz   not null,
    constraint ck_notification_type check (type in ('LOW_STOCK', 'OUT_OF_STOCK', 'STOCK_RESTORED'))
);

create index ix_notification_business_created on notification (business_id, created_at desc);
create index ix_notification_business_unread on notification (business_id) where is_read = false;
create index ix_notification_inventory on notification (inventory_id);
