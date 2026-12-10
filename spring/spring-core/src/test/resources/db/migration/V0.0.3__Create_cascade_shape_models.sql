create table shape_cascade_remove
(
    id              uuid not null primary key,
    created_at      timestamp,
    created_by      uuid,
    last_updated_at timestamp,
    last_updated_by uuid,
    version         bigint not null,
    metadata        jsonb default '{}',
    name            varchar(255) not null
);

create table shape_cascade_all
(
    id              uuid not null primary key,
    created_at      timestamp,
    created_by      uuid,
    last_updated_at timestamp,
    last_updated_by uuid,
    version         bigint not null,
    metadata        jsonb default '{}',
    name            varchar(255) not null
);

create table shape_cascade_target
(
    id              uuid not null primary key,
    created_at      timestamp,
    created_by      uuid,
    last_updated_at timestamp,
    last_updated_by uuid,
    version         bigint not null,
    metadata        jsonb default '{}',
    name            varchar(255) not null
);

create table shape_cascade_remove_targets
(
    owner_id  uuid not null references shape_cascade_remove (id),
    target_id uuid not null references shape_cascade_target (id),
    primary key (owner_id, target_id)
);

create table shape_cascade_all_targets
(
    owner_id  uuid not null references shape_cascade_all (id),
    target_id uuid not null references shape_cascade_target (id),
    primary key (owner_id, target_id)
);
