package com.joutio.screen.service;

import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.RoomScreen;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** L'écran d'un salon. Le lien de partage l'ouvre au premier venu : tout joueur connecté le lit. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RoomScreenService {

    private final RoomService rooms;
    private final PlayerService players;
    private final DuelPlayerService duelPlayers;

    public RoomScreen of(PlayerIdentifier me, RoomIdentifier id) {
        Room room = rooms.find(id).orElseThrow(RoomScreenService::notFound);
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        return RoomScreen.of(room, TopicItem.of(room.playedTopic(), language),
                duelPlayers.cards(RoomScreen.seated(room)));
    }

    private static Problem notFound() {
        return new Problem(HttpStatus.NOT_FOUND, "urn:joutio:room:notFound", "Unknown room");
    }
}
