package com.joutio.matchmaking.valueobject;

import java.time.Instant;

/**
 * Les règles d'un salon, selon son origine : combien il attend ses joueurs, quand la partie part, quand rappeler l'absent, et
 * combien un joueur peut en ouvrir.
 */
public interface RoomRules {

    static RoomRules of(RoomOrigin origin) {
        return switch (origin) {
            case CHALLENGE, REMATCH -> new StandardRoomRules();
            case SHARED -> new SharedRoomRules();
            case MATCHMAKING -> new MatchmakingRoomRules();
            case BOT -> new BotRoomRules();
        };
    }

    Instant expiresAt(Instant createdAt);

    Instant startsAt(Instant bothThereAt);

    Instant remindableAt(Instant calledAt);

    Quota quota();
}
