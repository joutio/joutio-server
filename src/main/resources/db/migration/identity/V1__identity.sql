create table account (
    id uuid primary key, created_at timestamptz not null, email text unique, birth_date date, terms_version text,
    staff boolean not null, deleted_at timestamptz, open_reports int not null default 0, total_reports int not null default 0,
    last_reported_at timestamptz, reports_revision bigint not null default 0, version bigint not null);

create table account_providers (account_id uuid not null references account, providers text not null, primary key (account_id, providers));

create table suspension (
    id uuid primary key, account_id uuid not null references account, reason text not null, note text, suspended_by uuid not null,
    since timestamptz not null, until timestamptz, reinstated_at timestamptz, reinstated_by uuid, reinstatement_reason text, reinstatement_note text);
create index suspension_account on suspension (account_id);
create index suspension_open on suspension (until) where reinstated_at is null;

create table premium (
    id uuid primary key, account_id uuid not null references account, source text not null, granted_by uuid not null, granted_at timestamptz not null,
    until timestamptz, expired_at timestamptz, revoked_at timestamptz, revoked_by uuid, revocation_note text);
create index premium_account on premium (account_id);
create index premium_open on premium (until) where revoked_at is null and expired_at is null;

create table one_time_code (
    id uuid primary key, email text not null, purpose text not null, hash text not null, attempts int not null, sent_at timestamptz not null,
    sent_that_day int not null, spent boolean not null, version bigint not null, unique (email, purpose));

create table sign_in (id uuid primary key, account uuid not null, channel text not null, expires_at timestamptz not null);

-- La table de Spring Authorization Server, telle qu'il la fournit.
create table oauth2_authorization (
    id varchar(100) primary key, registered_client_id varchar(100) not null, principal_name varchar(200) not null, authorization_grant_type varchar(100) not null,
    authorized_scopes varchar(1000), attributes text, state varchar(500),
    authorization_code_value text, authorization_code_issued_at timestamptz, authorization_code_expires_at timestamptz, authorization_code_metadata text,
    access_token_value text, access_token_issued_at timestamptz, access_token_expires_at timestamptz, access_token_metadata text,
    access_token_type varchar(100), access_token_scopes varchar(1000),
    oidc_id_token_value text, oidc_id_token_issued_at timestamptz, oidc_id_token_expires_at timestamptz, oidc_id_token_metadata text,
    refresh_token_value text, refresh_token_issued_at timestamptz, refresh_token_expires_at timestamptz, refresh_token_metadata text,
    user_code_value text, user_code_issued_at timestamptz, user_code_expires_at timestamptz, user_code_metadata text,
    device_code_value text, device_code_issued_at timestamptz, device_code_expires_at timestamptz, device_code_metadata text);
create index oauth2_authorization_principal on oauth2_authorization (principal_name);
create index oauth2_authorization_refresh on oauth2_authorization (refresh_token_value);
