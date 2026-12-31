-- Ce que possède et porte un joueur, repris du module progression, qui a créé ces tables.
alter table possession rename to owned_cosmetic;
alter table owned_cosmetic rename column article to cosmetic;
alter table owned_cosmetic add column acquired_at timestamptz;
update owned_cosmetic c set acquired_at = (select min(o.acquired_at) from possession_origins o where o.possession_id = c.id);
alter table owned_cosmetic alter column acquired_at set not null;
drop table possession_origins;
alter table locker rename to loadout;
alter table locker_traits rename to loadout_traits;
alter table loadout_traits rename column locker to loadout_id;

-- Ceux qui ont déjà le badge possèdent son emote, à la date du badge.
insert into owned_cosmetic (id, player, cosmetic, acquired_at, version)
select gen_random_uuid(), b.player, e.cosmetic, b.earned_at, 0
from earned_badge b join (values
    ('CHALLENGES', 'BRONZE', 'READY_EMOTE'),
    ('SERIES', 'BRONZE', 'COOL_EMOTE'),
    ('SOCIAL', 'BRONZE', 'HEART_EMOTE'),
    ('SPEED', 'ARGENT', 'WINK_EMOTE'),
    ('MASTER', 'ARGENT', 'STAR_EMOTE'),
    ('DUELIST', 'OR', 'ROCKET_EMOTE'),
    ('PERFECT', 'OR', 'SKULL_EMOTE'),
    ('WINNER', 'PLATINE', 'CROWN_EMOTE')) as e (badge, tier, cosmetic) on e.badge = b.badge and e.tier = b.tier;
