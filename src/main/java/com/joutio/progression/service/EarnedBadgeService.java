package com.joutio.progression.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.EarnedBadge;
import com.joutio.progression.aggregate.PlayerStatistics;
import com.joutio.progression.event.PlayerStatisticsEvent;
import com.joutio.progression.repository.EarnedBadges;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeStanding;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.TopicTally;
import com.joutio.shared.exception.ConcurrentChange;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class EarnedBadgeService {

    private final EarnedBadges badges;
    private final PlayerStatisticsService statistics;
    private final TopicMasteryService masteries;
    private final Clock clock;

    /** Tout le catalogue, dans son ordre. La série d'assiduité montrée est celle en cours, même une fois le palier gagné. */
    @Transactional(readOnly = true)
    public List<BadgeStanding> standings(PlayerIdentifier player) {
        Map<BadgeLevel, Instant> held = badges.findByPlayer(Association.forId(player)).stream()
                .collect(Collectors.toMap(EarnedBadge::getLevel, EarnedBadge::getEarnedAt));
        PlayerStatistics counted = statistics.of(player);
        TopicTally topics = masteries.tally(player);
        int dayStreak = statistics.dayStreak(player);
        return Arrays.stream(Badge.values()).map(badge -> {
            Map<BadgeTier, Instant> earned = tiers(badge, held);
            int current = badge.metric() == BadgeMetric.DAILY_STREAK ? dayStreak : counted.value(badge.metric(), topics, held.size());
            return new BadgeStanding(badge, badge.type() == BadgeType.FEAT ? earned.size() : current, earned);
        }).toList();
    }

    /** Les paliers que ce duel, déjà compté, fait gagner. */
    Set<BadgeLevel> earn(PlayerIdentifier player, DuelFact duel) {
        return earn(player, statistics.of(player).badgesAfter(duel, masteries.tally(player), levels(player)), duel.endedAt());
    }

    /** Le compteur et le badge qu'il fait gagner avancent ensemble. */
    @DomainEventHandler
    void on(PlayerStatisticsEvent event) {
        PlayerIdentifier player = event.player();
        earn(player, statistics.of(player).badges(masteries.tally(player), levels(player)), clock.instant());
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        badges.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    private Set<BadgeLevel> earn(PlayerIdentifier player, Set<BadgeLevel> earned, Instant now) {
        earned.forEach(level -> badges.save(new EarnedBadge(player, level, now)));
        return earned;
    }

    private Set<BadgeLevel> levels(PlayerIdentifier player) {
        return badges.findByPlayer(Association.forId(player)).stream().map(EarnedBadge::getLevel).collect(Collectors.toSet());
    }

    /** La date de chaque palier acquis. */
    private static Map<BadgeTier, Instant> tiers(Badge badge, Map<BadgeLevel, Instant> held) {
        Map<BadgeTier, Instant> earned = new EnumMap<>(BadgeTier.class);
        held.forEach((level, earnedAt) -> {
            if (level.badge() == badge) {
                earned.put(level.tier(), earnedAt);
            }
        });
        return earned;
    }
}
