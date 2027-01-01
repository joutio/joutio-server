alter table matchmaking alter column topic drop not null, alter column topic_category drop not null;
create index matchmaking_open on matchmaking (deadline_at) where status = 'SEARCHING';
