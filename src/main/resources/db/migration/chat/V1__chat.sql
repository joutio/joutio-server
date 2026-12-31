create table chat (
    id uuid primary key, room uuid, game uuid unique, first uuid not null, second uuid not null, opened_at timestamptz not null,
    first_read int not null, second_read int not null, version bigint not null, unique (room, first, second));
create index chat_first on chat (first);
create index chat_second on chat (second);
create table chat_message (
    id uuid primary key, chat uuid not null references chat, number int not null, author uuid not null, emote text, quick_reply text,
    sent_at timestamptz not null, check ((emote is null) <> (quick_reply is null)), unique (chat, number));
