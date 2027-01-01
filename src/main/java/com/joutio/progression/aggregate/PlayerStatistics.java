package com.joutio.progression.aggregate;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.PlayerStatisticsEvent.ChallengePlayed;
import com.joutio.progression.event.PlayerStatisticsEvent.FollowerGained;
import com.joutio.progression.identifier.PlayerStatisticsIdentifier;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.progression.valueobject.PlayerStatisticsRules;
import com.joutio.progression.valueobject.TopicTally;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Ce qu'un joueur a accumulé contre des humains : son bilan, ses séries et les compteurs de ses badges. Un entraînement n'y compte pas. */
@Getter
public class PlayerStatistics extends AbstractAggregateRoot<PlayerStatistics> implements AggregateRoot<PlayerStatistics, PlayerStatisticsIdentifier> {

    private final PlayerStatisticsIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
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
    private @Version Long version;

    public PlayerStatistics(PlayerIdentifier player) {
        this.id = new PlayerStatisticsIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    public PlayerStatistics played(DuelFact duel) {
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
        return this;
    }

    public PlayerStatistics followedBy(PlayerIdentifier follower) {
        if (followers.add(follower)) {
            registerEvent(new FollowerGained(id, player.getId()));
        }
        return this;
    }

    public PlayerStatistics challenged(GameIdentifier game) {
        if (challenges.add(game)) {
            registerEvent(new ChallengePlayed(id, player.getId()));
        }
        return this;
    }

    public int duels() {
        return wins + draws + losses;
    }

    public boolean opensDay(LocalDate day) {
        return !day.equals(lastActiveDay);
    }

    /** La série encore vivante : elle tombe à zéro après un jour entier sans jouer. */
    public int dayStreakOn(LocalDate today) {
        return lastActiveDay == null || lastActiveDay.isBefore(today.minusDays(1)) ? 0 : dayStreak;
    }

    /** Le compteur d'un badge ; {@code earned} : combien de paliers le joueur a déjà. */
    public int value(BadgeMetric metric, TopicTally topics, int earned) {
        return switch (metric) {
            case HUMAN_DUELS -> duels();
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
            case EARNED_BADGES -> earned;
            case ONE_SHOT -> 0;
        };
    }

    /** Les paliers que ce duel, déjà compté, fait gagner en plus de ceux que le joueur a. */
    public Set<BadgeLevel> badgesAfter(DuelFact duel, TopicTally topics, Set<BadgeLevel> held) {
        Set<BadgeLevel> granted = new HashSet<>();
        granted.add(new BadgeLevel(Badge.MASTER, BadgeTier.FER));
        if (duel.outcome() == DuelOutcome.WIN) {
            granted.add(BadgeLevel.first(Badge.FIRST_WIN));
        }
        if (duel.perfect()) {
            granted.add(BadgeLevel.first(Badge.PERFECT));
        }
        if (PlayerStatisticsRules.STANDARD.lightning(duel.tally().fast())) {
            granted.add(BadgeLevel.first(Badge.LIGHTNING));
        }
        if (PlayerStatisticsRules.STANDARD.streakMaster(winStreak)) {
            granted.add(BadgeLevel.first(Badge.STREAK_MASTER));
        }
        return newBadges(granted, topics, held);
    }

    /** Les paliers que ses compteurs font gagner en plus de ceux que le joueur a. */
    public Set<BadgeLevel> badges(TopicTally topics, Set<BadgeLevel> held) {
        return newBadges(Set.of(), topics, held);
    }

    /** Dans l'ordre du catalogue. Un badge de collection en compte un de plus : rangé en dernier, un seul passage suffit. */
    private Set<BadgeLevel> newBadges(Set<BadgeLevel> granted, TopicTally topics, Set<BadgeLevel> held) {
        Set<BadgeLevel> earned = new TreeSet<>();
        for (Badge badge : Badge.values()) {
            for (BadgeTier tier : badge.tiers()) {
                BadgeLevel level = new BadgeLevel(badge, tier);
                boolean reached = granted.contains(level)
                        || badge.type() == BadgeType.LADDER && value(badge.metric(), topics, held.size() + earned.size()) >= level.target();
                if (reached && !held.contains(level)) {
                    earned.add(level);
                }
            }
        }
        return earned;
    }
}
