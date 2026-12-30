create table game_result (
    id uuid primary key,
    game uuid not null unique,
    first uuid not null,
    second uuid not null,
    first_present boolean not null,
    second_present boolean not null,
    version bigint not null
);
create index game_result_first_present on game_result (first) where first_present;
create index game_result_second_present on game_result (second) where second_present;
