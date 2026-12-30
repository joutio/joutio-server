package com.joutio.screen.service;

import com.joutio.moderation.service.ContentNoticeService;
import com.joutio.moderation.service.QuestionReportService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.StaffTopicItem;
import com.joutio.screen.view.StaffTopicsScreen;
import com.joutio.screen.view.TopicItem;
import com.joutio.screen.view.TopicsScreen;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.StaffTopicFilter;
import com.joutio.topic.valueobject.TopicOrder;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

/** L'écran Sujets du staff : la recherche des joueurs, dans tous les sujets, brouillons compris. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StaffTopicsScreenService {

    private final TopicService topics;
    private final QuestionService questions;
    private final QuestionReportService reports;
    private final ContentNoticeService notices;
    private final PlayerService players;

    public StaffTopicsScreen topics(PlayerIdentifier me, StaffTopicFilter filter, boolean todo, boolean reported, TopicOrder order, Pageable page) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        Map<TopicIdentifier, Long> questioned = reports.openCounts();
        Map<TopicIdentifier, Long> noticed = notices.receivedByTopic();
        StaffTopicFilter waiting = todo ? filter.toModerate(questioned.keySet()) : filter;
        StaffTopicFilter wanted = reported ? waiting.among(noticed.keySet()) : waiting;
        Page<Topic> found = topics.moderated(wanted, order, page);
        Map<TopicIdentifier, Long> pending = questions.pendingCounts(found.map(Topic::getId).getContent());
        return new StaffTopicsScreen(
                TopicsScreen.Universe.of(topics.categories(wanted)),
                SearchResponse.of(found, topic -> new StaffTopicItem(TopicItem.of(topic, language), topic.getStatus(), topic.isClosed(),
                        Math.toIntExact(pending.getOrDefault(topic.getId(), 0L) + questioned.getOrDefault(topic.getId(), 0L)),
                        Math.toIntExact(noticed.getOrDefault(topic.getId(), 0L)))));
    }
}
