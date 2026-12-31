package com.joutio.progression.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.event.FollowEvent.PlayerFollowed;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerStatistics;
import com.joutio.progression.configuration.ProgressionProperties;
import com.joutio.progression.event.RoomPlayed;
import com.joutio.progression.repository.AllPlayerStatistics;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.shared.exception.ConcurrentChange;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class PlayerStatisticsService {

    private final AllPlayerStatistics statistics;
    private final ProgressionProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PlayerStatistics of(PlayerIdentifier player) {
        return statistics.findByPlayer(Association.forId(player)).orElseGet(() -> new PlayerStatistics(player));
    }

    /** La série de jours encore vivante aujourd'hui, comptée dans le fuseau des jours joués. */
    @Transactional(readOnly = true)
    public int dayStreak(PlayerIdentifier player) {
        return of(player).dayStreakOn(properties.dayOf(clock.instant()));
    }

    PlayerStatistics played(PlayerIdentifier player, DuelFact duel) {
        return statistics.save(of(player).played(duel));
    }

    @ApplicationModuleListener
    void on(PlayerFollowed event) {
        statistics.save(of(event.followed()).followedBy(event.follower()));
    }

    @ApplicationModuleListener
    void on(RoomPlayed event) {
        if (event.challenge()) {
            statistics.save(of(event.initiator()).challenged(event.game()));
        }
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        statistics.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }
}
