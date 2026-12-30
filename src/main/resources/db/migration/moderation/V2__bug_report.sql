create table bug_report (
    id uuid primary key, description text not null, platform text not null, app_version text, client_version text, server_version text not null,
    device text, screenshot_url text, reporter uuid, email text, received_at timestamptz not null, closed_at timestamptz,
    closed_by uuid, version bigint not null);
create index bug_report_open on bug_report (received_at) where closed_at is null;
create index bug_report_reporter on bug_report (reporter) where reporter is not null;
