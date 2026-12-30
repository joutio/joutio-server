package com.joutio.moderation.service;

import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import com.joutio.shared.exception.Problem;
import org.springframework.http.HttpStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.moderation.aggregate.ContentNotice;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.repository.ContentNotices;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import com.joutio.moderation.valueobject.NoticeStatus;
import com.joutio.moderation.valueobject.NotifierQuality;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.moderation.repository.ContentNotices.NoticedTopic;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class ContentNoticeService {

    private static final int MAX_PER_WINDOW = 5;
    private static final Duration WINDOW = Duration.ofHours(1);
    private static final int MAX_PAGE_SIZE = 100;

    private final ContentNotices notices;
    private final Clock clock;
    /** Les envois de la dernière heure, par adresse : en mémoire, perdus à un redémarrage. */
    private final Map<String, Deque<Instant>> recent = new ConcurrentHashMap<>();

    /** Une notification reçue. Un champ piège rempli vient d'un robot : même réponse, rien n'est enregistré. */
    public ContentNoticeIdentifier receive(String notifierName, String notifierEmail, NotifierQuality quality, String contentUrl,
                                           NoticeCategory category, String description, @Nullable String rightsEvidence,
                                           boolean goodFaith, boolean trapped, String address, @Nullable PlayerIdentifier reporter) {
        ContentNotice notice = new ContentNotice(notifierName, notifierEmail, quality, contentUrl, category, description, rightsEvidence,
                goodFaith, reporter, clock.instant());
        if (trapped) {
            return notice.getId();
        }
        throttle(address);
        return notices.save(notice).getId();
    }

    public ContentNotice decide(ContentNoticeIdentifier id, NoticeDecision decision, String reason, PlayerIdentifier by) {
        ContentNotice notice = notices.findById(id).orElseThrow(ContentNotice::notFound);
        return notices.save(notice.decide(decision, reason, by, clock.instant()));
    }

    @Transactional(readOnly = true)
    public ContentNotice notice(ContentNoticeIdentifier id) {
        return notices.findById(id).orElseThrow(ContentNotice::notFound);
    }

    /** Une page des notifications décidées, ou de celles qui attendent, d'un seul sujet s'il est donné ; par date de décision ou de réception. */
    @Transactional(readOnly = true)
    public Page<ContentNotice> page(@Nullable TopicIdentifier topic, boolean decided, Sort.Direction direction, int page, int size) {
        Set<NoticeStatus> statuses = decided ? Set.of(NoticeStatus.ACTIONED, NoticeStatus.REJECTED) : Set.of(NoticeStatus.RECEIVED);
        PageRequest wanted = PageRequest.of(page, size, Sort.by(direction, decided ? "decidedAt" : "receivedAt").and(Sort.by("id.id")));
        return topic == null ? notices.findByStatusIn(statuses, wanted) : notices.findByStatusInAndTopic(statuses, Association.forId(topic), wanted);
    }

    /** Les notifications d'un sujet qui attendent une décision. */
    @Transactional(readOnly = true)
    public long received(TopicIdentifier topic) {
        return notices.countByStatusAndTopic(NoticeStatus.RECEIVED, Association.forId(topic));
    }

    /** Les sujets dont une notification attend une décision, et combien, comptées en une lecture. */
    @Transactional(readOnly = true)
    public Map<TopicIdentifier, Long> receivedByTopic() {
        return notices.countByTopic(NoticeStatus.RECEIVED).stream()
                .collect(Collectors.toMap(it -> it.getTopic().getId(), NoticedTopic::getNotices));
    }

    /** Les notifications qui attendent une décision. */
    @Transactional(readOnly = true)
    public long received() {
        return notices.countByStatus(NoticeStatus.RECEIVED);
    }

    private void throttle(String address) {
        Instant now = clock.instant();
        recent.compute(address, (key, sent) -> {
            Deque<Instant> kept = sent == null ? new ArrayDeque<>() : sent;
            while (!kept.isEmpty() && kept.peekFirst().isBefore(now.minus(WINDOW))) {
                kept.pollFirst();
            }
            if (kept.size() >= MAX_PER_WINDOW) {
                throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:notice:tooMany",
                        "Too many notices from this address. Try again later or write to contacts@joutio.com");
            }
            kept.addLast(now);
            return kept;
        });
    }
}
