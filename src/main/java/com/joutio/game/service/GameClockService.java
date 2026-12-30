package com.joutio.game.service;

import com.joutio.game.event.GameEvent.GameCreated;
import com.joutio.game.event.GameEvent.GameScheduled;
import com.joutio.game.event.GameEvent.QuestionAnswered;
import com.joutio.game.event.GameEvent.QuestionRevealed;
import com.joutio.game.event.GameEvent.RoundAnnounced;
import com.joutio.game.event.GameEvent.RoundClosed;
import com.joutio.game.event.GameEvent.RoundStarted;
import com.joutio.game.identifier.GameIdentifier;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.event.TransactionalEventListener;

/** Fait avancer les parties à l'heure. Un minuteur perdu (redémarrage, base coupée) est rattrapé à la seconde suivante. */
@Service
@RequiredArgsConstructor
class GameClockService {

    private final GameService games;
    private final TaskScheduler taskScheduler;

    @TransactionalEventListener
    void on(GameCreated event) {
        advance(event.game(), event.readyBefore());
    }

    @TransactionalEventListener
    void on(GameScheduled event) {
        advance(event.game(), event.introAt());
    }

    @TransactionalEventListener
    void on(RoundAnnounced event) {
        advance(event.game(), event.shownAt());
    }

    @TransactionalEventListener
    void on(RoundStarted event) {
        advance(event.game(), event.revealAt());
    }

    @TransactionalEventListener
    void on(QuestionRevealed event) {
        advance(event.game(), event.nextStepAt());
    }

    @TransactionalEventListener
    void on(QuestionAnswered event) {
        advance(event.game(), event.nextStepAt());
    }

    @TransactionalEventListener
    void on(RoundClosed event) {
        if (event.nextIntroAt() != null) {
            advance(event.game(), event.nextIntroAt());
        }
    }

    @DomainEventHandler
    void on(SecondHasPassed second) {
        games.overdue().forEach(game -> advance(game, Instant.now()));
    }

    /** Chaque partie avance dans son propre fil : une partie en erreur ne retarde pas les autres. */
    private void advance(GameIdentifier game, Instant at) {
        taskScheduler.schedule(() -> games.advance(game), at);
    }
}
