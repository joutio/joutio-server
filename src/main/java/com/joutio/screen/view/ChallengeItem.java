package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Un défi en attente.
 *
 * @param opponent     l'autre joueur
 * @param remindableAt d'un défi envoyé seulement
 */
public record ChallengeItem(ChallengeIdentifier challengeId, PlayerCard opponent, TopicItem topic, boolean rematch, Instant issuedAt,
                            Instant expiresAt, @Nullable Instant remindableAt) {}
