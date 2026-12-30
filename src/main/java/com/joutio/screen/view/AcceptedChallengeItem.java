package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.ChallengeStatus;
import org.jspecify.annotations.Nullable;

/** Un défi accepté et son salon, jusqu'à sa purge. */
public record AcceptedChallengeItem(ChallengeIdentifier challengeId, PlayerCard opponent, TopicItem topic, boolean rematch, boolean sent,
                                    ChallengeStatus status, @Nullable RoomIdentifier roomId) {}
