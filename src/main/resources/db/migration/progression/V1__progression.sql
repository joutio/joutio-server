create table player_progress (
    id uuid primary key, player uuid not null unique, rating int not null, peak_rating int not null, rated_games int not null,
    wins int not null, draws int not null, losses int not null, win_streak int not null, best_win_streak int not null, best_score int not null,
    perfect_duels int not null, fast_answers int not null, illustrated_answers int not null,
    day_streak int not null, best_day_streak int not null, last_active_day date, version bigint not null);
create table player_progress_followers (player_progress_id uuid not null references player_progress, id uuid not null, primary key (player_progress_id, id));
create table player_progress_challenges (player_progress_id uuid not null references player_progress, id uuid not null, primary key (player_progress_id, id));
create table player_progress_badges (
    player_progress_id uuid not null references player_progress, badge text not null, tier text not null, earned_at timestamptz not null,
    primary key (player_progress_id, badge, tier));
create table topic_progress (
    id uuid primary key, player uuid not null, topic uuid not null, xp int not null, games int not null, version bigint not null, unique (player, topic));
create index topic_progress_topic on topic_progress (topic, xp desc, player);
create table topic_month (
    id uuid primary key, topic_progress_id uuid not null references topic_progress, player uuid not null, topic uuid not null,
    month date not null, xp int not null, unique (topic_progress_id, month));
create index topic_month_ranking on topic_month (topic, month, xp desc, player);
create table topic_progress_titles (
    topic_progress_id uuid not null references topic_progress, tier text not null, unlocked_at timestamptz not null, primary key (topic_progress_id, tier));
create table locker (
    id uuid primary key, player uuid not null unique, avatar_style text, title_topic uuid, title_tier text, version bigint not null);
create table locker_traits (locker uuid not null references locker, name text not null, value text not null, primary key (locker, name));
create table duel_reward (
    id uuid primary key, player uuid not null, game uuid not null, opponent uuid not null, day date not null, xp int not null, victory_bonus int not null,
    rating int not null, rating_change int not null, rated boolean not null, streak_day int, unique (player, game));
create index duel_reward_day on duel_reward (player, day);
create table duel_reward_badges (
    duel_reward_id uuid not null references duel_reward, badge text not null, tier text not null, primary key (duel_reward_id, badge, tier));
create table duel_reward_tiers (duel_reward_id uuid not null references duel_reward, tier text not null, primary key (duel_reward_id, tier));
