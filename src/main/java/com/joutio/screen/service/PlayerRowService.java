package com.joutio.screen.service;

import com.joutio.game.service.GameService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.service.VisitService;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.PlayerRowItem;
import com.joutio.screen.view.PlayerRowItem.Presence;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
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
        Map<PlayerIdentifier, Instant> lastSeen = visits.lastSeen(players);
        return players.stream()
                .filter(byId::containsKey)
                .map(player -> row(byId.get(player), presence.apply(player), lastSeen.get(player)))
                .toList();
    }

    private static PlayerRowItem row(PlayerCard player, Presence presence, @Nullable Instant lastSeenAt) {
        return new PlayerRowItem(player, presence, presence == Presence.OFFLINE && !player.suspended() ? lastSeenAt : null);
    }

    public Presence presence(PlayerIdentifier player) {
        return presences(List.of(player)).apply(player);
    }

    /** Ceux de ces joueurs qui sont en ligne, du plus disponible au moins disponible : libres, dans un salon, en partie. */
    public List<Set<PlayerIdentifier>> mostAvailable(List<PlayerIdentifier> players) {
        List<PlayerIdentifier> online = List.copyOf(visits.connected(players));
        Map<Presence, Set<PlayerIdentifier>> byPresence = online.stream().collect(Collectors.groupingBy(presences(online), Collectors.toSet()));
        return Stream.of(Presence.ONLINE, Presence.IN_ROOM, Presence.IN_GAME).map(it -> byPresence.getOrDefault(it, Set.of())).toList();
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
