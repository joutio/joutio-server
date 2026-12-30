package com.joutio.screen.service;

import com.joutio.game.service.GameService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.service.VisitService;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.PlayerRowItem;
import com.joutio.screen.view.PlayerRowItem.Presence;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Les lignes d'une liste de joueurs, avec leur présence. Un joueur sans profil est omis. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PlayerRowService {

    private final PlayerCardService cards;
    private final VisitService visits;
    private final GameService games;
    private final RoomService rooms;

    public List<PlayerRowItem> of(List<PlayerIdentifier> players) {
        Map<PlayerIdentifier, PlayerCard> byId = cards.of(players);
        Function<PlayerIdentifier, Presence> presence = presences(players);
        return players.stream()
                .filter(byId::containsKey)
                .map(player -> new PlayerRowItem(byId.get(player), presence.apply(player)))
                .toList();
    }

    public Presence presence(PlayerIdentifier player) {
        return presences(List.of(player)).apply(player);
    }

    /** Une partie en cours l'emporte sur un salon resté ouvert. */
    private Function<PlayerIdentifier, Presence> presences(List<PlayerIdentifier> players) {
        Set<PlayerIdentifier> online = visits.connected(players);
        Set<PlayerIdentifier> playing = games.playing(online);
        Set<PlayerIdentifier> waiting = rooms.present(online);
        return player -> {
            if (!online.contains(player)) {
                return Presence.OFFLINE;
            }
            if (playing.contains(player)) {
                return Presence.IN_GAME;
            }
            return waiting.contains(player) ? Presence.IN_ROOM : Presence.ONLINE;
        };
    }
}
