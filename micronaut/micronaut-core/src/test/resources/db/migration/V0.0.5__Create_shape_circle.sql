create table shape_circle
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

create table shape_circle_peers
(
    owner_id uuid not null references shape_circle (id),
    peer_id  uuid not null references shape_circle (id),
    primary key (owner_id, peer_id)
);
