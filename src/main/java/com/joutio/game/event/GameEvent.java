package com.joutio.game.event;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.topic.event.TopicPlayed;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.identifier.TopicPlayIdentifier;
import com.joutio.topic.valueobject.AnsweredQuestion;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.List;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

/** Ce qui arrive à une partie : un événement par changement, avec l'heure de l'étape qu'il ouvre. */
public sealed interface GameEvent extends DomainEvent {

    GameIdentifier game();

    List<PlayerIdentifier> players();

    record GameCreated(GameIdentifier game, List<PlayerIdentifier> players, Instant readyBefore) implements GameEvent {}

    /** Tout le monde est prêt : la première manche a son heure. */
    record GameScheduled(GameIdentifier game, List<PlayerIdentifier> players, Instant introAt) implements GameEvent {}

    /** La manche s'annonce ; sa question suit. */
    record RoundAnnounced(GameIdentifier game, List<PlayerIdentifier> players, int round, Instant shownAt) implements GameEvent {}

    /** La question s'affiche. Après une coupure du serveur, la même manche recommence. */
    record RoundStarted(GameIdentifier game, List<PlayerIdentifier> players, int round, Instant revealAt) implements GameEvent {}

    /** Les réponses apparaissent : on peut répondre. */
    record QuestionRevealed(GameIdentifier game, List<PlayerIdentifier> players, int round, Instant nextStepAt) implements GameEvent {}

    record QuestionAnswered(GameIdentifier game, List<PlayerIdentifier> players, int round, PlayerIdentifier player, Instant nextStepAt) implements GameEvent {}

    /** Tout le monde a répondu, ou le temps est écoulé. */
    record RoundClosed(GameIdentifier game, List<PlayerIdentifier> players, int round, @Nullable Instant nextIntroAt) implements GameEvent {}

    record GameForfeited(GameIdentifier game, List<PlayerIdentifier> players, PlayerIdentifier forfeiter) implements GameEvent {}

    /** La partie est jouée. Ce que les autres modules comptent est ici : ils n'ont pas à relire les manches. */
    record GameEnded(GameIdentifier game,
                     TopicIdentifier topic,
                     List<PlayerIdentifier> players,
                     @Nullable BotDifficulty bot,
                     @Nullable PlayerIdentifier winner,
                     DuelTally first,
                     DuelTally second,
                     List<AnsweredQuestion> answers,
                     Instant endedAt) implements GameEvent, TopicPlayed {

        @Override
        public TopicPlayIdentifier play() {
            return new TopicPlayIdentifier(game.id());
        }
    }

    record GameCancelled(GameIdentifier game, List<PlayerIdentifier> players, CancelReason reason) implements GameEvent {}
}
