package com.joutio.matchmaking.problem;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.problem.Problem;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus d'un salon. */
public abstract sealed class RoomProblem extends Problem {

    private RoomProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private RoomProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class RoomNotFound extends RoomProblem {

        public RoomNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:room:notFound", "Cette salle n'existe pas");
        }
    }

    public static final class RoomAlreadyFull extends RoomProblem {

        public RoomAlreadyFull(PlayerIdentifier player) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:room:alreadyFull", "Cette salle a déjà un second participant",
                    Map.of("playerId", player.id()));
        }
    }

    public static final class PlayerNotInvited extends RoomProblem {

        public PlayerNotInvited(PlayerIdentifier player) {
            super(HttpStatus.FORBIDDEN, "urn:joutio:room:notInvited", "Ce joueur n'est pas l'invité de cette salle",
                    Map.of("playerId", player.id()));
        }
    }

    public static final class PlayerNotInRoom extends RoomProblem {

        public PlayerNotInRoom(PlayerIdentifier player) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:room:playerNotInRoom", "Ce joueur ne peut pas annuler cette salle",
                    Map.of("playerId", player.id()));
        }
    }

    public static final class RoomAlreadyOpen extends RoomProblem {

        public RoomAlreadyOpen() {
            super(HttpStatus.CONFLICT, "urn:joutio:room:alreadyOpenOnTopic", "A room is already open for this player on this topic");
        }
    }

    public static final class RoomQuotaExceeded extends RoomProblem {

        public RoomQuotaExceeded(int limit, int premiumLimit) {
            super(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:room:quotaExceeded", "The player has reached the maximum number of open rooms",
                    Map.of("limit", limit, "premiumLimit", premiumLimit));
        }
    }

    public static final class RoomReminderNotAllowed extends RoomProblem {

        public RoomReminderNotAllowed(PlayerIdentifier player) {
            super(HttpStatus.FORBIDDEN, "urn:joutio:room:reminderNotAllowed", "Ce joueur ne peut pas relancer cette salle",
                    Map.of("playerId", player.id()));
        }
    }

    public static final class RoomReminderUnavailable extends RoomProblem {

        public RoomReminderUnavailable() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:room:reminderUnavailable", "Aucun adversaire absent à relancer");
        }
    }

    public static final class RoomReminderCooldown extends RoomProblem {

        public RoomReminderCooldown(Instant remindableAt) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:room:reminderCooldown", "Prochaine relance possible à " + remindableAt,
                    Map.of("remindableAt", remindableAt));
        }
    }

    public static final class DifficultyNotAllowed extends RoomProblem {

        public DifficultyNotAllowed() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:request:invalidParameter", "A shared room has no difficulty");
        }
    }
}
