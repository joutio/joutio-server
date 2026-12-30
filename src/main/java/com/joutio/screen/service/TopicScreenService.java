package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.TopicProgressService;
import com.joutio.progression.valueobject.LeaderboardScope;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.screen.view.LeaderboardRowItem;
import com.joutio.screen.view.MasteryItem;
import com.joutio.screen.view.TopicScreen;
import com.joutio.screen.view.TopicTitleItem;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.entity.TopicMember;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicFollowService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicDescription;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

/** La fiche d'un sujet publié. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TopicScreenService {

    private static final int TOP = 10;
    private static final int RECENT_GAMES = 10;

    private final TopicService topics;
    private final TopicFollowService follows;
    private final QuestionService questions;
    private final PlayerService players;
    private final TopicProgressService progress;
    private final LockerService lockers;
    private final GameService games;
    private final LeaderboardScreenService leaderboards;
    private final MatchService matches;

    public TopicScreen of(PlayerIdentifier me, TopicIdentifier id) {
        Topic topic = topics.find(id).filter(Topic::published)
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:topic:notFound", "This topic does not exist"));
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        TopicProgress mine = progress.of(me, id).orElse(null);
        List<Game> recent = games.history(me, new GameHistoryFilter(id, null, null, null),
                PageRequest.of(0, RECENT_GAMES, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
        List<LeaderboardRowItem> top = leaderboards.rows(id, null, LeaderboardScope.WORLD, me, PageRequest.of(0, TOP)).content();
        TopicDescription description = topic.getDescriptions().getOrDefault(language, topic.getDescriptions().get(Language.FR));
        return new TopicScreen(
                topic.getId(),
                topic.name(language),
                description == null ? null : description.description(),
                topic.getCategory(),
                topic.getBannerUrl(),
                topic.getPictogramUrl(),
                topic.isOfficial(),
                topic.isClosed(),
                Math.toIntExact(follows.followers(id)),
                Math.toIntExact(questions.approvedCount(id)),
                follows.follows(me, id),
                topic.member(me).map(TopicMember::getRole).orElse(null),
                topic.actionsOf(topics.requester(me), topic.frozen(topics.standing(topic))),
                MasteryItem.of(mine == null ? 0 : mine.getXp()),
                games.answered(me, id),
                top,
                leaderboards.mine(id, null, LeaderboardScope.WORLD, me),
                matches.of(me, recent, language),
                titles(topic, mine, me, language));
    }

    private List<TopicTitleItem> titles(Topic topic, TopicProgress mine, PlayerIdentifier me, Language language) {
        Map<TitleTier, Instant> unlocked = mine == null ? Map.of() : mine.getTitles();
        WornTitle worn = lockers.find(me).flatMap(Locker::title).orElse(null);
        return Arrays.stream(TitleTier.values())
                .map(tier -> new TopicTitleItem(
                        tier,
                        topic.title(tier, language),
                        tier.getXp(),
                        unlocked.get(tier),
                        new WornTitle(topic.getId(), tier).equals(worn)))
                .toList();
    }
}
