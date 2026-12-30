package com.joutio.screen.view;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * L'arène d'un duel vue par l'un de ses joueurs. Le client précharge {@code questionImageUrls}, dans l'ordre des manches,
 * pendant le face-à-face : une connexion faible ne coûte pas de temps de réponse.
 */
public record DuelScreen(GameIdentifier gameId, TopicItem topic, DuelPlayerCard me, @Nullable DuelPlayerCard opponent,
                         @Nullable EquippedTitleItem myTitle, @Nullable EquippedTitleItem opponentTitle,
                         @Nullable BotDifficulty botDifficulty, List<String> questionImageUrls, DuelState state) {}
