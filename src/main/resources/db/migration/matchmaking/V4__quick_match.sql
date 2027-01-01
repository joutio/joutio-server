-- Une partie rapide : un joueur partant, sans échéance, jusqu'à ce qu'un autre la rejoigne. Une seule ouverte à la fois par joueur.
create table quick_match (
    id uuid primary key, player uuid not null, topic uuid, rating integer not null, availability text not null, created_at timestamptz not null,
    answer_before timestamptz, ended_at timestamptz, opponent uuid, room uuid, version bigint not null);
create unique index quick_match_open on quick_match (player) where ended_at is null;
create index quick_match_topic on quick_match (topic) where ended_at is null;
create index quick_match_ended on quick_match (ended_at);
