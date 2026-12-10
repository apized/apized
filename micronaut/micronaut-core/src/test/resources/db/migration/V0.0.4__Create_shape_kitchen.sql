create table shape_kitchen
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

create table shape_kitchen_primary_tags
(
    owner_id uuid not null references shape_kitchen (id),
    tag_id   uuid not null references shape_tag (id),
    primary key (owner_id, tag_id)
);

create table shape_kitchen_secondary_tags
(
    owner_id uuid not null references shape_kitchen (id),
    tag_id   uuid not null references shape_tag (id),
    primary key (owner_id, tag_id)
);
