create table player (
    id uuid primary key, pseudonym text not null, bio text, country text, banner_url text,
    language text not null, auto_train_on_timeout boolean not null, version bigint not null);
create unique index player_pseudonym on player (upper(pseudonym));

create table follow (
    id uuid primary key, follower uuid not null, followed uuid not null, since timestamptz not null, unique (follower, followed));
create index follow_followed on follow (followed);

create table block (
    id uuid primary key, blocker uuid not null, blocked uuid not null, since timestamptz not null, unique (blocker, blocked));
create index block_blocked on block (blocked);
