-- La table de ShedLock, telle qu'il la fournit.
create table shedlock (name varchar(64) primary key, lock_until timestamptz not null, locked_at timestamptz not null, locked_by varchar(255) not null);

-- Les tables de Spring Session, telles qu'il les fournit : la connexion d'un navigateur survit à un changement d'instance.
create table spring_session (
    primary_id char(36) not null constraint spring_session_pk primary key, session_id char(36) not null, creation_time bigint not null,
    last_access_time bigint not null, max_inactive_interval int not null, expiry_time bigint not null, principal_name varchar(100));
create unique index spring_session_ix1 on spring_session (session_id);
create index spring_session_ix2 on spring_session (expiry_time);
create index spring_session_ix3 on spring_session (principal_name);
create table spring_session_attributes (
    session_primary_id char(36) not null references spring_session on delete cascade, attribute_name varchar(200) not null, attribute_bytes bytea not null,
    primary key (session_primary_id, attribute_name));
