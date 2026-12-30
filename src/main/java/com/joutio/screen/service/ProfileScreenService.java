package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.progression.service.TopicProgressService;
import com.joutio.progression.valueobject.BadgeStanding;
import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.screen.view.*;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** Mon profil, son édition et ses sujets joués. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProfileScreenService {

    private static final int DONUT = 5;
    private static final int RECENT_TITLES = 5;
    private static final int RECENT_GAMES = 10;
    private static final Sort MOST_PLAYED = Sort.by(Sort.Order.desc("games"), Sort.Order.asc("topic"));

    private final PlayerService players;
    private final FollowService follows;
    private final PlayerCardService cards;
    private final PlayerProgressService progress;
    private final TopicProgressService topicProgress;
    private final LockerService lockers;
    private final GameService games;
    private final TopicItemService topics;
    private final MatchService matches;

    public ProfileScreen profile(PlayerIdentifier me) {
        Optional<Player> player = players.find(me);
        Language language = player.map(Player::getLanguage).orElse(Language.FR);
        PlayerProgress duels = progress.of(me);
        WornTitle worn = lockers.find(me).flatMap(Locker::title).orElse(null);
        List<TopicProgress> mostPlayed = topicProgress.played(me, PageRequest.of(0, DONUT, MOST_PLAYED)).getContent();
        List<UnlockedTitle> titles = topicProgress.titles(me, null, Sort.Direction.DESC, 0, RECENT_TITLES).getContent();
        TopicItemService.NamedTopics named = topics.named(Stream.of(
                mostPlayed.stream().map(it -> it.getTopic().getId()),
                titles.stream().map(it -> it.topic().getId()),
                Stream.ofNullable(worn).map(WornTitle::topic)).flatMap(it -> it).distinct().toList(), language);
        List<Game> recent = games.history(me, GameHistoryFilter.ALL,
                PageRequest.of(0, RECENT_GAMES, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
        int played = duels.getWins() + duels.getDraws() + duels.getLosses();
        return new ProfileScreen(
                cards.of(List.of(me)).get(me),
                player.map(Player::getBanner).map(banner -> banner.bannerUrl()).orElse(null),
                named.equipped(worn),
                duels.getRatedGames() > 0 ? duels.getRating() : null,
                duels.getPeakRating(),
                player.map(Player::getCountry).map(country -> country.country()).orElse(null),
                player.map(Player::getBio).map(bio -> bio.bio()).orElse(null),
                played,
                Math.toIntExact(follows.followers(me)),
                Math.toIntExact(follows.following(me)),
                new ProfileScreen.Statistics(progress.dayStreak(me), duels.getWins(), duels.getDraws(), duels.getLosses(),
                        donut(mostPlayed, played, named.items())),
                badges(progress.badges(me)),
                titles.stream().map(named::title).toList(),
                matches.of(me, recent, language));
    }

    public ProfileEditScreen edit(PlayerIdentifier me) {
        Player player = players.find(me).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:profile:notFound", "No profile exists for this player"));
        return new ProfileEditScreen(
                player.getPseudonym().pseudonym(),
                player.getBio() == null ? null : player.getBio().bio(),
                player.getCountry() == null ? null : player.getCountry().country(),
                player.getBanner() == null ? null : player.getBanner().bannerUrl(),
                lockers.find(me).flatMap(Locker::avatar).map(PlayerAvatar::of).orElse(null));
    }

    public SearchResponse<PlayedTopicItem> playedTopics(PlayerIdentifier me, int page, int size) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        Page<TopicProgress> played = topicProgress.played(me, PageRequest.of(page, size, MOST_PLAYED));
        Map<TopicIdentifier, TopicItem> named = topics.byId(played.stream().map(it -> it.getTopic().getId()).toList(), language);
        return SearchResponse.of(played, it -> new PlayedTopicItem(named.get(it.getTopic().getId()), it.getTopic().getId(),
                it.getGames(), it.getXp(), TitleTier.of(it.getXp())));
    }

    private static TopicsDonut donut(List<TopicProgress> mostPlayed, int played, Map<TopicIdentifier, TopicItem> named) {
        List<TopicsDonut.Segment> segments = mostPlayed.stream()
                .map(it -> new TopicsDonut.Segment(named.get(it.getTopic().getId()), it.getTopic().getId(), it.getGames()))
                .toList();
        int shown = segments.stream().mapToInt(TopicsDonut.Segment::games).sum();
        return new TopicsDonut(segments, Math.max(0, played - shown));
    }

    private static BadgeCollection badges(List<BadgeStanding> standings) {
        List<BadgeCollectionItem> badges = standings.stream()
                .sorted(Comparator.comparing(it -> it.badge().family()))
                .map(BadgeCollectionItem::of)
                .toList();
        int earned = standings.stream().mapToInt(it -> it.earned().size()).sum();
        int total = standings.stream().mapToInt(it -> it.badge().tiers().size()).sum();
        return new BadgeCollection(earned, total, badges);
    }
}
