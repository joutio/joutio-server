-- L'heure de la partie, une fois les deux joueurs là.
alter table room add column starts_at timestamptz;
create index room_starting on room (starts_at) where status = 'WAITING_PLAYERS';
