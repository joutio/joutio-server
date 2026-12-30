package com.joutio.screen.view;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.game.valueobject.Seat;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import java.time.Instant;
import java.util.List;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;

/**
 * Ce qui bouge dans un duel, vu par le lecteur et poussé en entier : le client garde la plus haute {@code version}.
 *
 * @param ready             le lecteur s'est déjà dit prêt ; sur une partie annulée faute de préparation, c'est l'autre qui manquait
 * @param opponentForfeitAt l'adversaire n'a plus de connexion : sans retour avant cet instant, il perd par forfait
 */
public record DuelState(GameIdentifier gameId, GameStatus status, boolean ready, @Nullable Instant startedAt, @Nullable Instant endedAt,
                        @Nullable PlayerIdentifier winnerId, @Nullable PlayerIdentifier forfeiterId, @Nullable CancelReason cancelReason,
                        int myScore, int opponentScore, List<DuelRound> rounds,
                        @Nullable Instant opponentForfeitAt, long version) {

    public static DuelState of(Game game, PlayerIdentifier reader, Language language, @Nullable Instant opponentForfeitAt) {
        Seat me = game.seatOf(reader);
        return new DuelState(game.getId(), game.getStatus(), game.ready(me), game.getCreatedAt(), game.getEndedAt(),
                idOf(game.getWinner()), idOf(game.getForfeiter()), game.getCancelReason(), game.score(me), game.score(me.other()),
                game.getRounds().stream().map(it -> DuelRound.of(it, me, language)).toList(), opponentForfeitAt, game.getVersion());
    }

    private static @Nullable PlayerIdentifier idOf(@Nullable Association<Player, PlayerIdentifier> player) {
        return player == null ? null : player.getId();
    }
}
