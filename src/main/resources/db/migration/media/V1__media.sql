create table media_asset (
    id                 uuid primary key,
    object_key         varchar(512)  not null,
    url                varchar(1024) not null,
    content_type       varchar(64)   not null,
    size_bytes         bigint        not null,
    width              integer       not null,
    height             integer       not null,
    sha256             varchar(64)   not null,
    uploaded_by        uuid          not null,
    created_at         timestamptz   not null,
    last_uploaded_at   timestamptz   not null,
    rights_declared_at timestamptz,
    terms_version      varchar(32),
    source_note        varchar(255),
    unique (uploaded_by, sha256)
);

create index media_asset_object_key on media_asset (object_key);
create index media_asset_sha256 on media_asset (sha256);
create index media_asset_uploaded_by on media_asset (uploaded_by);
