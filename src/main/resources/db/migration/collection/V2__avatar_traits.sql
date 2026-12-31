-- Ceux qui ont déjà le badge possèdent son trait d'avatar, à la date du badge.
insert into owned_cosmetic (id, player, cosmetic, acquired_at, version)
select gen_random_uuid(), b.player, t.cosmetic, b.earned_at, 0
from earned_badge b join (values
    ('VISION', 'BRONZE', 'MICAH_ROUND_GLASSES_TRAIT'),
    ('PRECISION', 'BRONZE', 'MICAH_SQUARE_GLASSES_TRAIT')) as t (badge, tier, cosmetic) on t.badge = b.badge and t.tier = b.tier;
