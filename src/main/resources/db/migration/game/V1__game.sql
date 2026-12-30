create table game (
    id uuid primary key, topic uuid not null, topic_category text not null, topic_banner_url text, topic_pictogram_url text,
    topic_official boolean not null, topic_search text not null, first uuid not null, second uuid not null,
    first_rating int not null, second_rating int not null, bot text,
    created_at timestamptz not null, status text not null, first_ready boolean not null, second_ready boolean not null,
    current_round int not null, next_step_at timestamptz, ended_at timestamptz,
    first_score int not null, second_score int not null,
    winner uuid, forfeiter uuid, cancel_reason text, version bigint not null);
create index game_next_step_at on game (next_step_at) where next_step_at is not null;
create index game_first on game (first, ended_at desc);
create index game_second on game (second, ended_at desc);
create table game_topic_names (
    game_id uuid not null references game, language text not null, name text not null, primary key (game_id, language));
create table game_topic_titles (
    game_id uuid not null references game, language text not null, tier text not null, title text not null,
    primary key (game_id, language, tier));
create table round (
    id uuid primary key, game_id uuid not null references game, number int not null, question uuid not null,
    correct text not null, image_url text, difficulty text, bot_choice text, thinking_ms bigint, status text not null,
    intro_at timestamptz, shown_at timestamptz, reveal_at timestamptz, revealed_at timestamptz, answer_deadline_at timestamptz,
    closed_at timestamptz, unique (game_id, number));
create table round_wordings (
    round_id uuid not null references round, language text not null, text text not null,
    a text not null, b text not null, c text not null, d text not null, image_alt text,
    primary key (round_id, language));
create table round_answers (
    round_id uuid not null references round, seat text not null, choice text, points int not null, time_ms bigint not null,
    primary key (round_id, seat));
