create table room (
    id uuid primary key, topic uuid not null, origin text not null, bot text, initiator uuid not null, second uuid,
    initiator_present boolean not null, second_present boolean not null, initiator_called_at timestamptz, second_called_at timestamptz,
    topic_category text not null, topic_banner_url text, topic_pictogram_url text, topic_official boolean not null,
    status text not null, created_at timestamptz not null, expires_at timestamptz not null, ended_at timestamptz, game uuid, failure_reason text, version bigint not null);
create table room_topic_names (room_id uuid not null references room, language text not null, name text not null, primary key (room_id, language));
create table room_topic_titles (
    room_id uuid not null references room, language text not null, tier text not null, title text not null, primary key (room_id, language, tier));
create index room_initiator on room (initiator) where status = 'WAITING_PLAYERS';
create index room_second on room (second) where status = 'WAITING_PLAYERS';
create index room_expiring on room (expires_at) where status = 'WAITING_PLAYERS';
create unique index room_shared on room (initiator, topic) where status = 'WAITING_PLAYERS' and origin = 'SHARED';
create table challenge (
    id uuid primary key, issuer uuid not null, opponent uuid not null, topic uuid not null, rematch_of uuid, status text not null, created_at timestamptz not null,
    expires_at timestamptz not null, remindable_at timestamptz not null, ended_at timestamptz, room uuid, version bigint not null);
create unique index challenge_pending on challenge (topic, least(issuer, opponent), greatest(issuer, opponent)) where status = 'PENDING';
create index challenge_issuer on challenge (issuer);
create index challenge_opponent on challenge (opponent);
create table matchmaking (
    id uuid primary key, player uuid not null, topic uuid not null, topic_category text not null, topic_banner_url text, topic_pictogram_url text, topic_official boolean not null, rating int not null, status text not null, created_at timestamptz not null,
    deadline_at timestamptz, ended_at timestamptz, opponent uuid, room uuid, version bigint not null);
create table matchmaking_topic_names (matchmaking_id uuid not null references matchmaking, language text not null, name text not null, primary key (matchmaking_id, language));
create table matchmaking_topic_titles (
    matchmaking_id uuid not null references matchmaking, language text not null, tier text not null, title text not null, primary key (matchmaking_id, language, tier));
create index matchmaking_searching on matchmaking (topic) where status = 'SEARCHING';
