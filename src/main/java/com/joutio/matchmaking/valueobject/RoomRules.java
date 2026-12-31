package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/**
 * Les règles d'un salon, selon son origine : combien il attend ses joueurs, quand la partie part, quand rappeler l'absent,
 * et combien un joueur peut en ouvrir.
 */
public record RoomRules(Duration open, Duration beforeStart, Duration betweenReminders, Quota quota) implements ValueObject {

    public static RoomRules of(RoomOrigin origin) {
        Duration day = Duration.ofDays(1);
        // L'arrivée du second joueur à l'écran, puis 3 s pour annuler.
        Duration announced = Duration.ofSeconds(4);
        Duration reminders = Duration.ofSeconds(10);
        return switch (origin) {
            case SHARED -> new RoomRules(day, announced, reminders, new Quota(5, 20));
            // Le défi a déjà eu son plafond.
            case CHALLENGE, REMATCH -> new RoomRules(day, announced, reminders, Quota.UNLIMITED);
            // Appariés, ils viennent d'être là tous les deux et ont demandé à jouer tout de suite.
            case MATCHMAKING -> new RoomRules(Duration.ofSeconds(10), Duration.ZERO, reminders, Quota.UNLIMITED);
            case BOT -> new RoomRules(day, Duration.ZERO, reminders, new Quota(5, 5));
        };
    }

    public Instant expiresAt(Instant createdAt) {
        return createdAt.plus(open);
    }

    public Instant startsAt(Instant bothThereAt) {
        return bothThereAt.plus(beforeStart);
    }

    public Instant remindableAt(Instant calledAt) {
        return calledAt.plus(betweenReminders);
    }
}
