package com.joutio.screen.view;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.valueobject.Availability;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * La coque, présente sur tous les onglets : la cloche, la pastille de Social (les défis reçus en attente et les salons de défi pas
 * encore lancés), la pastille Modération (ce qui
 * attend dans les sujets que le joueur gère), la revanche reçue à proposer et les parties en cours à rejoindre, les plus récentes d'abord,
 * et l'éclair : combien de joueurs attendent un adversaire, le lecteur compris, et sa propre partie rapide.
 */
public record ShellScreen(int unreadNotifications, long challengesBadge, long moderationBadge, @Nullable IncomingRematch incomingRematch,
                          List<ActiveGame> activeGames, int waitingPlayers, OwnQuickMatch quickMatch) {

    /** Une revanche reçue : qui la propose, sur quel sujet, jusqu'à quand. */
    public record IncomingRematch(ChallengeIdentifier challengeId, PlayerCard challenger, TopicItem topic, Instant expiresAt) {}

    /** L'éclair du lecteur : sa carte, et sa partie rapide quand il en a ouvert une ({@code quickMatchId} et {@code availability} absents sinon), sur un sujet ou au hasard. */
    public record OwnQuickMatch(@Nullable SeekerCard card, @Nullable QuickMatchIdentifier quickMatchId, @Nullable TopicItem topic, @Nullable Availability availability) {}

    /** Une partie en cours ; sans adversaire contre le bot. */
    public record ActiveGame(GameIdentifier gameId, TopicItem topic, @Nullable PlayerCard opponent, Instant createdAt) {}
}
