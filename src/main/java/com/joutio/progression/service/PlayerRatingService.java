package com.joutio.progression.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.repository.PlayerRatings;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.shared.exception.ConcurrentChange;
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
public class PlayerRatingService {

    private final PlayerRatings ratings;

    @Transactional(readOnly = true)
    public PlayerRating of(PlayerIdentifier player) {
        return ratings.findByPlayer(Association.forId(player)).orElseGet(() -> new PlayerRating(player));
    }

    /** {@code opponentRating} : l'Elo de l'adversaire avant ce duel. */
    PlayerRating played(PlayerIdentifier player, int opponentRating, DuelOutcome outcome) {
        return ratings.save(of(player).played(opponentRating, outcome));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        ratings.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }
}
