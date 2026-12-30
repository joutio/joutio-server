package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
import com.joutio.presence.service.VisitService;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.screen.view.*;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** La fiche d'un joueur, lisible même bloqué, dans un sens ou dans l'autre. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PlayerScreenService {

    private static final int RECENT_GAMES = 10;

    private final PlayerService players;
    private final PlayerCardService cards;
    private final FollowService follows;
    private final BlockService blocks;
    private final VisitService visits;
    private final PlayerRowService rows;
    private final PlayerProgressService progress;
    private final LockerService lockers;
    private final GameService games;
    private final TopicItemService topics;
    private final MatchService matches;

    public PlayerScreen of(PlayerIdentifier me, PlayerIdentifier id) {
        Player player = players.find(id).orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:profile:notFound", "No profile exists for this player"));
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        PlayerProgress duels = progress.of(id);
        WornTitle worn = lockers.find(id).flatMap(Locker::title).orElse(null);
        TopicItemService.NamedTopics named = topics.of(List.of(), worn, language);
        List<Game> recent = games.history(me,
                new GameHistoryFilter(null, id, true, null),
                PageRequest.of(0, RECENT_GAMES, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
        return new PlayerScreen(
                cards.of(List.of(id)).get(id),
                player.getBanner() == null ? null : player.getBanner().bannerUrl(),
                named.equipped(worn),
                duels.getRatedGames() > 0 ? duels.getRating() : null,
                player.getCountry() == null ? null : player.getCountry().country(),
                player.getBio() == null ? null : player.getBio().bio(),
                rows.presence(id),
                visits.lastSeenAt(id).orElse(null),
                follows.follows(me, id),
                blocks.blocks(me, id),
                games.between(me, id),
                matches.of(me, recent, language));
    }
}
