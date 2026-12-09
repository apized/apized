create table shape_article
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

create table shape_tag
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

create table shape_article_tags
(
    article_id uuid not null references shape_article (id),
    tag_id     uuid not null references shape_tag (id),
    primary key (article_id, tag_id)
);
