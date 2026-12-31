-- L'Elo, les compteurs et les badges acquis ont chacun leur table.
create table player_rating (
    id uuid primary key, player uuid not null unique, rating int not null, peak_rating int not null, rated_games int not null, version bigint not null);
insert into player_rating (id, player, rating, peak_rating, rated_games, version)
select gen_random_uuid(), player, rating, peak_rating, rated_games, 0 from player_progress;

create table earned_badge (
    id uuid primary key, player uuid not null, badge text not null, tier text not null, earned_at timestamptz not null, unique (player, badge, tier));
insert into earned_badge (id, player, badge, tier, earned_at)
select gen_random_uuid(), p.player, b.badge, b.tier, b.earned_at
from player_progress p join player_progress_badges b on b.player_progress_id = p.id;
drop table player_progress_badges;

alter table player_progress drop column rating, drop column peak_rating, drop column rated_games;
alter table player_progress rename to player_statistics;
alter table player_progress_followers rename to player_statistics_followers;
alter table player_statistics_followers rename column player_progress_id to player_statistics_id;
alter table player_progress_challenges rename to player_statistics_challenges;
alter table player_statistics_challenges rename column player_progress_id to player_statistics_id;

alter table topic_progress rename to topic_mastery;
alter index topic_progress_topic rename to topic_mastery_topic;
alter table topic_month rename column topic_progress_id to topic_mastery_id;
alter table topic_progress_titles rename to topic_mastery_titles;
alter table topic_mastery_titles rename column topic_progress_id to topic_mastery_id;

alter table duel_reward rename to duel_gains;
alter index duel_reward_day rename to duel_gains_day;
alter table duel_reward_badges rename to duel_gains_badges;
alter table duel_gains_badges rename column duel_reward_id to duel_gains_id;
alter table duel_reward_tiers rename to duel_gains_tiers;
alter table duel_gains_tiers rename column duel_reward_id to duel_gains_id;
