create table server (id uuid primary key, alive_at timestamptz not null, version bigint not null);

create table visit (
    id uuid primary key, player uuid not null unique, leaves_at timestamptz, last_seen_at timestamptz, version bigint not null);
create index visit_leaving on visit (leaves_at) where leaves_at is not null;

-- L'instance peut avoir disparu avant ses connexions : pas de clé étrangère vers elle.
create table connection (id uuid primary key, visit_id uuid not null references visit, server uuid not null, closes_at timestamptz);
create index connection_visit on connection (visit_id);
create index connection_server on connection (server, closes_at);
