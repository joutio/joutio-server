package com.joutio.progression.aggregate;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.PlayerProgressEvent.BadgeEarned;
import com.joutio.progression.event.PlayerProgressEvent.RewardUnlocked;
import com.joutio.progression.identifier.PlayerProgressIdentifier;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.progression.valueobject.TopicTally;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Ce qu'un joueur a accumulé contre des humains : son Elo, son bilan, ses séries et ses badges. Un entraînement n'y compte pas. */
@Getter
public class PlayerProgress extends AbstractAggregateRoot<PlayerProgress> implements AggregateRoot<PlayerProgress, PlayerProgressIdentifier> {

    public static final int INITIAL_RATING = 200;
    private static final int K = 20;
    private static final int LIGHTNING = 5;
    private static final int STREAK_MASTER = 10;
    /** Le palier qui ouvre le style d'avatar Micah. */
    public static final BadgeRung MICAH_REWARD = new BadgeRung(Badge.ASSIDUITY, BadgeTier.BRONZE);

    private final PlayerProgressIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private int rating = INITIAL_RATING;
    private int peakRating = INITIAL_RATING;
    private int ratedGames;
    private int wins;
    private int draws;
    private int losses;
    private int winStreak;
    private int bestWinStreak;
    private int bestScore;
    private int perfectDuels;
    private int fastAnswers;
    private int illustratedAnswers;
    private int dayStreak;
    private int bestDayStreak;
    private @Nullable LocalDate lastActiveDay;
    /** Se désabonner puis revenir ne compte qu'une fois. */
    private final @ElementCollection Set<PlayerIdentifier> followers = new HashSet<>();
    private final @ElementCollection Set<GameIdentifier> challenges = new HashSet<>();
    private final @ElementCollection @Column(name = "earned_at") Map<BadgeRung, Instant> badges = new HashMap<>();
    private @Version Long version;

    public PlayerProgress(PlayerIdentifier player) {
        this.id = new PlayerProgressIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    /** L'Elo que ce duel fait gagner ou perdre. Il ne descend jamais sous zéro. */
    public int ratingChange(int opponentRating, DuelOutcome outcome) {
        double expected = 1 / (1 + Math.pow(10, (opponentRating - rating) / 400.0));
        return (int) Math.max(0, Math.round(rating + K * (outcome.getElo() - expected))) - rating;
    }

    /** Compte un duel et rend les paliers de badges qu'il fait gagner, dans l'ordre du catalogue. */
    public Set<BadgeRung> played(DuelFact duel, boolean rated, int ratingChange, TopicTally topics) {
        if (rated) {
            rating += ratingChange;
            peakRating = Math.max(peakRating, rating);
            ratedGames++;
        }
        switch (duel.outcome()) {
            case WIN -> wins++;
            case DRAW -> draws++;
            case LOSS -> losses++;
        }
        winStreak = duel.outcome() == DuelOutcome.WIN ? winStreak + 1 : 0;
        bestWinStreak = Math.max(bestWinStreak, winStreak);
        bestScore = Math.max(bestScore, duel.tally().score());
        perfectDuels += duel.perfect() ? 1 : 0;
        fastAnswers += duel.tally().fast();
        illustratedAnswers += duel.tally().illustrated();
        if (opensDay(duel.day())) {
            dayStreak = duel.day().minusDays(1).equals(lastActiveDay) ? dayStreak + 1 : 1;
            bestDayStreak = Math.max(bestDayStreak, dayStreak);
            lastActiveDay = duel.day();
        }
        Set<BadgeRung> granted = new HashSet<>();
        granted.add(new BadgeRung(Badge.MASTER, BadgeTier.FER));
        if (duel.outcome() == DuelOutcome.WIN) {
            granted.add(feat(Badge.FIRST_WIN));
        }
        if (duel.perfect()) {
            granted.add(feat(Badge.PERFECT));
        }
        if (duel.tally().fast() >= LIGHTNING) {
            granted.add(feat(Badge.LIGHTNING));
        }
        if (winStreak >= STREAK_MASTER) {
            granted.add(feat(Badge.STREAK_MASTER));
        }
        return earn(granted, topics, duel.endedAt());
    }

    public PlayerProgress followedBy(PlayerIdentifier follower, TopicTally topics, Instant now) {
        if (followers.add(follower)) {
            earn(Set.of(), topics, now);
        }
        return this;
    }

    public PlayerProgress challenged(GameIdentifier game, TopicTally topics, Instant now) {
        if (challenges.add(game)) {
            earn(Set.of(), topics, now);
        }
        return this;
    }

    public boolean opensDay(LocalDate day) {
        return !day.equals(lastActiveDay);
    }

    /** La série encore vivante : elle tombe à zéro après un jour entier sans jouer. */
    public int dayStreakOn(LocalDate today) {
        return lastActiveDay == null || lastActiveDay.isBefore(today.minusDays(1)) ? 0 : dayStreak;
    }

    public boolean micahUnlocked() {
        return badges.containsKey(MICAH_REWARD);
    }

    public int value(BadgeMetric metric, TopicTally topics) {
        return switch (metric) {
            case HUMAN_DUELS -> wins + draws + losses;
            case HUMAN_WINS -> wins;
            case TOPIC_MASTERY -> topics.best();
            case DISTINCT_TOPICS -> topics.played();
            case WIN_STREAK -> bestWinStreak;
            case PERFECT_DUELS -> perfectDuels;
            case FAST_ANSWERS -> fastAnswers;
            case DAILY_STREAK -> bestDayStreak;
            case FOLLOWERS_GAINED -> followers.size();
            case CHALLENGES_SENT -> challenges.size();
            case IMAGE_CORRECT -> illustratedAnswers;
            case EARNED_BADGES -> badges.size();
            case ONE_SHOT -> 0;
        };
    }

    private static BadgeRung feat(Badge badge) {
        return new BadgeRung(badge, badge.tiers().getFirst());
    }

    /** Un badge de collection en compte un de plus : le catalogue le range en dernier, un seul passage suffit. */
    private Set<BadgeRung> earn(Set<BadgeRung> granted, TopicTally topics, Instant now) {
        Set<BadgeRung> earned = new TreeSet<>();
        for (Badge badge : Badge.values()) {
            for (BadgeTier tier : badge.tiers()) {
                BadgeRung rung = new BadgeRung(badge, tier);
                boolean reached = granted.contains(rung) || badge.type() == BadgeType.LADDER && value(badge.metric(), topics) >= rung.target();
                if (reached && badges.putIfAbsent(rung, now) == null) {
                    earned.add(rung);
                    registerEvent(new BadgeEarned(id, player.getId(), rung));
                    if (rung.equals(MICAH_REWARD)) {
                        registerEvent(new RewardUnlocked(id, player.getId()));
                    }
                }
            }
        }
        return earned;
    }
}
