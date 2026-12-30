package com.joutio.screen.view;

import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** L'écran d'un salon. Les joueurs assis y sont, l'initiateur d'abord, le bot d'un entraînement compris. */
public record RoomScreen(RoomIdentifier roomId, RoomOrigin origin, TopicItem topic, List<DuelPlayerCard> players,
                         @Nullable BotDifficulty botDifficulty, RoomState state) {

    public static RoomScreen of(Room room, TopicItem topic, Map<PlayerIdentifier, DuelPlayerCard> cards) {
        return new RoomScreen(room.getId(), room.getOrigin(), topic,
                seated(room).stream().map(cards::get).filter(Objects::nonNull).toList(), room.getBot(), RoomState.of(room));
    }

    /** Les places occupées : {@code Room.players()} ne rend que les humains. */
    public static List<PlayerIdentifier> seated(Room room) {
        return Stream.of(room.getInitiator(), room.getSecond()).filter(Objects::nonNull).map(it -> it.getId()).toList();
    }
}
