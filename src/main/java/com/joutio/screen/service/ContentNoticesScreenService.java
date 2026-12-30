package com.joutio.screen.service;

import com.joutio.moderation.aggregate.ContentNotice;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.service.ContentNoticeService;
import com.joutio.moderation.valueobject.NoticeStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.ContentNoticeAction;
import com.joutio.screen.view.ContentNoticeItem;
import com.joutio.screen.view.ContentNoticeScreen;
import com.joutio.screen.view.ContentNoticesScreen;
import com.joutio.screen.view.ModerationSort;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Modération › Contenus : les contenus notifiés comme illicites, ceux d'un sujet, et le dossier de l'un d'eux. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ContentNoticesScreenService {

    private final ContentNoticeService notices;
    private final TopicService topics;
    private final PlayerService players;
    private final PlayerCardService cards;

    public ContentNoticesScreen notices(PlayerIdentifier me, @Nullable TopicIdentifier topic, boolean decided, ModerationSort sort, int page, int size) {
        Page<ContentNotice> found = notices.page(topic, decided, sort == ModerationSort.RECENT ? Sort.Direction.DESC : Sort.Direction.ASC, page, size);
        Map<TopicIdentifier, TopicItem> shown = topics(me, Stream.concat(Stream.ofNullable(topic), found.stream().flatMap(it -> topic(it).stream()))
                .distinct().toList());
        return new ContentNoticesScreen(topic == null ? null : shown.get(topic), topic == null ? notices.received() : notices.received(topic),
                SearchResponse.of(found, notice -> ContentNoticeItem.of(notice, topic(notice).map(shown::get).orElse(null))));
    }

    public ContentNoticeScreen notice(PlayerIdentifier me, ContentNoticeIdentifier id) {
        ContentNotice notice = notices.notice(id);
        PlayerIdentifier reporter = notice.getReporterUserId() == null ? null : notice.getReporterUserId().getId();
        return new ContentNoticeScreen(notice.getId(), notice.getCategory(),
                topic(notice).map(it -> topics(me, List.of(it)).get(it)).orElse(null),
                notice.getContentUrl(), notice.getDescription(), notice.getRightsEvidence(), notice.getNotifierName(), notice.getNotifierEmail(),
                notice.getNotifierQuality(), reporter == null ? null : cards.of(Set.of(reporter)).get(reporter), notice.getReceivedAt(),
                notice.getDecision(), notice.getDecisionReason(), notice.getDecidedAt(),
                notice.getStatus() == NoticeStatus.RECEIVED ? Set.of(ContentNoticeAction.DECIDE) : Set.of());
    }

    private static Optional<TopicIdentifier> topic(ContentNotice notice) {
        return Optional.ofNullable(notice.getTopic()).map(it -> Objects.requireNonNull(it.getId()));
    }

    /** Un sujet supprimé est absent. */
    private Map<TopicIdentifier, TopicItem> topics(PlayerIdentifier me, Collection<TopicIdentifier> ids) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        return topics.byId(ids).values().stream().map(it -> TopicItem.of(it, language)).collect(Collectors.toMap(TopicItem::topicId, it -> it));
    }
}
