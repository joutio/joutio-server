-- Le salon d'un défi accepté, tant qu'il attend ses joueurs. Les notifications déjà écrites n'ouvrent rien.
alter table notification add column room uuid;
create index notification_room on notification (room);
