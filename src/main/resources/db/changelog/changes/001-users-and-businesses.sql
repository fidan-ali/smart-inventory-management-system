--liquibase formatted sql

--changeset horeca:001-users
create table users (
    id            bigserial primary key,
    email         varchar(255) not null,
    password_hash varchar(100) not null,
    full_name     varchar(150) not null,
    created_at    timestamptz  not null,
    updated_at    timestamptz  not null,
    constraint uq_users_email unique (email),
    constraint ck_users_email_lowercase check (email = lower(email))
);

--changeset horeca:001-business
create table business (
    id          bigserial primary key,
    name        varchar(150) not null,
    description varchar(1000),
    created_by  bigint       not null references users (id),
    created_at  timestamptz  not null,
    updated_at  timestamptz  not null
);

create table business_membership (
    id          bigserial primary key,
    business_id bigint      not null references business (id) on delete cascade,
    user_id     bigint      not null references users (id) on delete cascade,
    role        varchar(20) not null,
    created_at  timestamptz not null,
    updated_at  timestamptz not null,
    constraint uq_membership_business_user unique (business_id, user_id),
    constraint ck_membership_role check (role in ('MANAGER', 'EMPLOYEE'))
);

create index ix_membership_user on business_membership (user_id);
