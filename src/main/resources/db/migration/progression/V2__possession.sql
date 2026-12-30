create table possession (
    id uuid primary key, player uuid not null, article text not null, version bigint not null, unique (player, article));
create table possession_origins (
    possession_id uuid not null references possession, origin text not null, acquired_at timestamptz not null, primary key (possession_id, origin));

-- Ceux qui ont déjà le badge possèdent son article, à la date du badge.
insert into possession (id, player, article, version)
select gen_random_uuid(), p.player, 'MICAH_AVATAR', 0
from player_progress p join player_progress_badges b on b.player_progress_id = p.id
where b.badge = 'ASSIDUITY' and b.tier = 'BRONZE';
insert into possession_origins (possession_id, origin, acquired_at)
select o.id, 'BADGE', b.earned_at
from possession o join player_progress p on p.player = o.player join player_progress_badges b on b.player_progress_id = p.id
where b.badge = 'ASSIDUITY' and b.tier = 'BRONZE';
