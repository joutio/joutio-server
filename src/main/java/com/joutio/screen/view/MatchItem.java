package com.joutio.screen.view;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.GameOutcome;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Une partie vue par le joueur.
 *
 * @param topic        tel qu'il était quand la partie a commencé
 * @param opponent     absent contre le bot, ou quand l'adversaire n'existe plus
 * @param xp           absente tant que la partie n'est pas comptée, et pour un entraînement
 * @param ratingChange absente aussi quand le duel n'était pas classé
 * @param playedAt     la fin, sinon la création
 */
public record MatchItem(GameIdentifier gameId, @Nullable TopicItem topic, @Nullable PlayerCard opponent, OpponentType opponentType,
                        @Nullable BotDifficulty botDifficulty, GameOutcome outcome, int score, int opponentScore, @Nullable Integer xp,
                        @Nullable Integer ratingChange, Instant playedAt) {

    public enum OpponentType {BOT, HUMAN}
}
