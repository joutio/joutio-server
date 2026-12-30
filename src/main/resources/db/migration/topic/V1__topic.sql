create table topic (
    id uuid primary key, creator uuid not null, category text, banner_url text, pictogram_url text, official boolean not null,
    closed boolean not null, closed_reason text, search_text text not null, updated_by uuid not null, status text not null, plays int not null, created_at timestamptz not null, updated_at timestamptz not null, fresh_at timestamptz, version bigint not null);
create table topic_member (
    id uuid primary key, topic uuid not null references topic, player uuid not null, role text not null, added_at timestamptz not null, unique (topic, player));
create index topic_member_player on topic_member (player);
create table topic_names (topic_id uuid not null references topic, language text not null, name text not null, primary key (topic_id, language));
create table topic_descriptions (topic_id uuid not null references topic, language text not null, description text not null, primary key (topic_id, language));
create table topic_titles (
    topic_id uuid not null references topic, language text not null, tier text not null, title text not null, primary key (topic_id, language, tier));

create table question (
    id uuid primary key, topic uuid not null, creator uuid not null, correct text not null, image_url text, status text not null, difficulty text,
    answers int not null, correct_answers int not null, rejection_reason text, suspension_reason text, suspension_note text, suspended_at timestamptz,
    suspended_by uuid, reinstated_at timestamptz, restored_at timestamptz, archive_note text, archived_at timestamptz, archived_by uuid, open_reports int not null, reports_revision bigint not null default 0,
    search_text text not null, text_fr text, translated boolean not null, created_at timestamptz not null, updated_at timestamptz not null,
    updated_by uuid not null, version bigint not null);
create index question_topic on question (topic, status);
create index question_creator on question (creator);
create table question_wordings (
    question_id uuid not null references question, language text not null, text text not null,
    a text not null, b text not null, c text not null, d text not null, image_alt text, primary key (question_id, language));

create table topic_play (id uuid primary key, topic uuid not null, ended_at timestamptz not null);
create index topic_play_topic on topic_play (topic, ended_at);

create table topic_follow (id uuid primary key, player uuid not null, topic uuid not null, since timestamptz not null, unique (player, topic));
create index topic_follow_topic on topic_follow (topic);

create table starter_topic (id uuid primary key, checksum text not null, version bigint not null);
