-- Un message reçu : ce qu'il dit, et l'écran où le lire. Une ligne qui en remplace une pas encore lue ne fait pas sonner.
alter table notification add column emote text;
alter table notification add column quick_reply text;
alter table notification add column quiet boolean not null default false;
create index notification_game on notification (recipient, game) where type = 'CHAT_MESSAGE';
alter table push_message add column room uuid;
