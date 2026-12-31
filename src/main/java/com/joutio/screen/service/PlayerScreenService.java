package com.joutio.screen.service;

import com.joutio.collection.aggregate.Loadout;
import com.joutio.collection.service.LoadoutService;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.game.aggregate.Game;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.problem.PlayerProblem.ProfileNotFound;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
import com.joutio.presence.service.VisitService;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.screen.view.*;
import com.joutio.shared.valueobject.Language;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
    private final PlayerRatingService ratings;
    private final LoadoutService loadouts;
    private final GameService games;
    private final TopicItemService topics;
    private final MatchService matches;

    public PlayerScreen of(PlayerIdentifier me, PlayerIdentifier id) {
        Player player = players.find(id).orElseThrow(ProfileNotFound::new);
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        PlayerRating rating = ratings.of(id);
        WornTitle worn = loadouts.find(id).flatMap(Loadout::title).orElse(null);
        TopicItemService.NamedTopics named = topics.of(List.of(), worn, language);
        List<Game> recent = games.history(me,
                new GameHistoryFilter(null, id, true, null),
                PageRequest.of(0, RECENT_GAMES, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
        return new PlayerScreen(
                cards.of(List.of(id)).get(id),
                player.getBanner() == null ? null : player.getBanner().bannerUrl(),
                named.equipped(worn),
                rating.getRatedGames() > 0 ? rating.getRating() : null,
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
