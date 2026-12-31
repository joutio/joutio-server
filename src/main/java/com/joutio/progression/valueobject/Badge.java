package com.joutio.progression.valueobject;

import java.util.List;
import java.util.Optional;

/**
 * Catalogue des **badges**. Un badge appartient à une {@link BadgeFamily}, a un {@link BadgeType} et se mesure sur une
 * {@link BadgeMetric}. Ce qu'un joueur acquiert est un {@link BadgeLevel} : un badge à un palier.
 *
 * <p>Douze **échelles**, une par compteur, montent les sept {@link BadgeTier} (fer → diamant), chacun à sa cible : de quoi
 * afficher une progression (« 7 / 15 ») et laisser une raison de continuer. Quatre **exploits** ({@code FIRST_WIN},
 * {@code LIGHTNING}, {@code PERFECT}, {@code STREAK_MASTER}) sont des faits ponctuels, acquis d'un coup, à un seul palier.
 *
 * <p>Le serveur ne nomme aucun badge : les textes sont ceux de {@code @joutio/client}, d'après le code et le compteur.
 *
 * <p>**Portée** : un entraînement contre bot n'acquiert aucun badge, exploits compris ; les compteurs ne progressent que
 * sur les duels entre joueurs, les abonnements gagnés et les défis lancés.
 */
public enum Badge {

    FIRST_WIN(BadgeTier.BRONZE),
    LIGHTNING(BadgeTier.ARGENT),
    PERFECT(BadgeTier.OR),
    STREAK_MASTER(BadgeTier.PLATINE),

    DUELIST(BadgeFamily.VOLUME, BadgeMetric.HUMAN_DUELS, 1, 5, 15, 40, 100, 300, 1_000),
    WINNER(BadgeFamily.VICTORY, BadgeMetric.HUMAN_WINS, 2, 5, 15, 40, 100, 300, 1_000),
    /** XP du sujet le mieux maîtrisé, sur les seuils des paliers de maîtrise. */
    MASTER(BadgeFamily.MASTERY, BadgeMetric.TOPIC_MASTERY, 1, 500, 1_500, 4_000, 9_000, 21_000, 45_000),
    SERIES(BadgeFamily.SERIES, BadgeMetric.WIN_STREAK, 3, 6, 15, 35, 75, 150, 300),
    ASSIDUITY(BadgeFamily.ASSIDUITY, BadgeMetric.DAILY_STREAK, 3, 7, 14, 30, 60, 120, 365),
    PRECISION(BadgeFamily.PRECISION, BadgeMetric.PERFECT_DUELS, 3, 8, 20, 50, 120, 300, 1_000),
    SPEED(BadgeFamily.SPEED, BadgeMetric.FAST_ANSWERS, 15, 40, 100, 250, 600, 1_500, 5_000),
    VISION(BadgeFamily.VISION, BadgeMetric.IMAGE_CORRECT, 10, 25, 60, 150, 400, 1_000, 3_000),
    SOCIAL(BadgeFamily.SOCIAL, BadgeMetric.FOLLOWERS_GAINED, 3, 10, 30, 75, 150, 300, 600),
    CHALLENGES(BadgeFamily.CHALLENGES, BadgeMetric.CHALLENGES_SENT, 2, 5, 15, 50, 100, 250, 500),
    EXPLORER(BadgeFamily.EXPLORATION, BadgeMetric.DISTINCT_TOPICS, 3, 8, 15, 25, 45, 75, 103),
    /** Compte les paliers et les exploits acquis : déclaré en dernier, pour voir ceux que le même fait vient d'apporter. */
    COLLECTOR(BadgeFamily.COLLECTION, BadgeMetric.EARNED_BADGES, 8, 20, 35, 50, 65, 78, 85);

    private final BadgeType type;
    private final BadgeFamily family;
    private final BadgeMetric metric;
    private final List<BadgeTier> tiers;
    private final List<Integer> targets;

    /** Un exploit. */
    Badge(BadgeTier tier) {
        this.type = BadgeType.FEAT;
        this.family = BadgeFamily.EXPLOIT;
        this.metric = BadgeMetric.ONE_SHOT;
        this.tiers = List.of(tier);
        this.targets = List.of(1);
    }

    /** Une échelle : une cible par palier, du fer au diamant. */
    Badge(BadgeFamily family, BadgeMetric metric, Integer... targets) {
        this.type = BadgeType.LADDER;
        this.family = family;
        this.metric = metric;
        this.tiers = List.of(BadgeTier.values());
        this.targets = List.of(targets);
    }

    public BadgeType type() {
        return type;
    }

    public BadgeFamily family() {
        return family;
    }

    public BadgeMetric metric() {
        return metric;
    }

    /** Ses paliers, du plus bas au plus haut ; un exploit n'en a qu'un. */
    public List<BadgeTier> tiers() {
        return tiers;
    }

    /** Cible du compteur à l'un de ses paliers ({@code 1} pour un exploit). */
    public int target(BadgeTier tier) {
        return targets.get(tiers.indexOf(tier));
    }

    /** Le palier au-dessus, absent d'un exploit et du dernier palier. */
    public Optional<BadgeTier> tierAfter(BadgeTier tier) {
        return tiers.stream().filter(it -> it.compareTo(tier) > 0).findFirst();
    }
}
