create table reported_question (
    id uuid primary key, question uuid not null unique, topic uuid not null, author uuid, revision bigint not null, version bigint not null);
create index reported_question_topic on reported_question (topic);

create table question_report (
    id uuid primary key, reported_question uuid not null references reported_question, reporter uuid not null, game uuid not null, comment text,
    language text not null, played_text text not null, played_image_url text, played_correct_answer text not null, status text not null,
    reported_at timestamptz not null, reviewed_by uuid, reviewed_at timestamptz, note text);
create unique index question_report_open on question_report (reported_question, reporter) where status = 'OPEN';

create table question_report_reasons (
    question_report_id uuid not null references question_report, reasons text not null, primary key (question_report_id, reasons));

create table question_report_played_answers (
    question_report_id uuid not null references question_report, choice text not null, played_answers text not null,
    primary key (question_report_id, choice));

create table reported_player (id uuid primary key, player uuid not null unique, revision bigint not null, version bigint not null);

create table player_report (
    id uuid primary key, reported_player uuid not null references reported_player, reporter uuid not null, reported_pseudonym text,
    context text not null, game uuid, comment text, status text not null, reported_at timestamptz not null, reviewed_by uuid,
    reviewed_at timestamptz, note text);
create unique index player_report_open on player_report (reported_player, reporter) where status = 'OPEN';

create table player_report_reasons (
    player_report_id uuid not null references player_report, reasons text not null, primary key (player_report_id, reasons));

create table content_notice (
    id uuid primary key, status text not null, notifier_name text not null, notifier_email text not null, notifier_quality text not null,
    content_url text not null, topic uuid, category text not null, description text not null, rights_evidence text, good_faith boolean not null,
    reporter_user_id uuid, received_at timestamptz not null, decided_at timestamptz, decided_by uuid, decision text, decision_reason text,
    version bigint not null);
create index content_notice_queue on content_notice (status, received_at);
create index content_notice_topic on content_notice (topic, status);
