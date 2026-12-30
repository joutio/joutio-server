create table notification (
    id uuid primary key, recipient uuid not null, type text not null, source uuid not null, occurred_at timestamptz not null,
    created_at timestamptz not null, actor uuid, pseudonym text, topic uuid, game uuid, reason text, expires_at timestamptz,
    read_at timestamptz, version bigint not null, unique (type, source, recipient, occurred_at));
create index notification_inbox on notification (recipient, created_at desc);
create index notification_source on notification (type, source);
create index notification_actor on notification (actor);
create index notification_expiry on notification (expires_at);

create table notification_preferences (id uuid primary key, player uuid not null unique, version bigint not null);

create table notification_preferences_disabled (
    notification_preferences uuid not null references notification_preferences, category text not null,
    primary key (notification_preferences, category));

create table push_device (
    id uuid primary key, installation_id text not null unique, player uuid not null, token text not null unique, platform text not null,
    version bigint not null);
create index push_device_player on push_device (player);

create table push_message (
    id uuid primary key, notification uuid not null, recipient uuid not null, device uuid not null, token text not null, type text not null,
    source uuid not null, game uuid, expires_at timestamptz not null, created_at timestamptz not null, status text not null, ticket text,
    attempts integer not null, due_at timestamptz not null, version bigint not null);
create index push_message_due on push_message (status, due_at);
