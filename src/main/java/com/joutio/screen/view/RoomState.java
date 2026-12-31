package com.joutio.screen.view;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.valueobject.RoomFailureReason;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.matchmaking.valueobject.RoomStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Ce qui bouge dans un salon : son statut, les places, l'heure de la partie, la partie créée ou le motif d'échec. */
public record RoomState(RoomStatus status, Instant expiresAt, List<Place> places, @Nullable Instant startsAt, @Nullable GameIdentifier gameId,
                        @Nullable RoomFailureReason failureReason) {

    public enum Role {INITIATOR, INVITEE, GUEST}

    /** {@code remindableAt} : quand ce joueur pourra rappeler l'absent, rien s'il ne l'a pas appelé. */
    public record Place(PlayerIdentifier playerId, Role role, boolean present, @Nullable Instant remindableAt) {}

    public static RoomState of(Room room) {
        return new RoomState(room.getStatus(), room.getExpiresAt(),
                RoomScreen.seated(room).stream().map(player -> placeOf(room, player)).toList(), room.getStartsAt(),
                room.getGame() == null ? null : room.getGame().getId(), room.getFailureReason());
    }

    private static Place placeOf(Room room, PlayerIdentifier player) {
        Role role = Role.INVITEE;
        if (room.getInitiator().pointsTo(player)) {
            role = Role.INITIATOR;
        } else if (room.getOrigin() == RoomOrigin.SHARED) {
            role = Role.GUEST;
        }
        return new Place(player, role, room.present(player), room.remindableAt(player));
    }
}
