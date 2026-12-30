package com.joutio.topic.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.media.service.MediaService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.repository.Topics.Categorized;
import com.joutio.topic.valueobject.ClosureReason;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.SearchText;
import com.joutio.topic.valueobject.StaffTopicFilter;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicDescription;
import com.joutio.topic.valueobject.TopicFilter;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicOrder;
import com.joutio.topic.valueobject.TopicStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class TopicService {

    private final Topics topics;
    private final QuestionService questions;
    private final CreatorService creators;
    private final Clock clock;
    private final MediaService media;

    void create(Topic topic) {
        topics.save(topic);
    }

    /**
     * Un brouillon vide, officiel quand le staff le crée. Les brouillons se comptent en {@code SERIALIZABLE} : deux
     * créations simultanées ne dépassent pas le plan.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TopicIdentifier create(PlayerIdentifier creator) {
        Instant now = clock.instant();
        TopicIdentifier id = new TopicIdentifier(UUID.randomUUID());
        Topic topic = new Topic(id, creator, Map.of(), null, now);
        topics.save(topic.drafted(requester(creator), drafts(creator)));
        return id;
    }

    /** Le joueur peut-il commencer un brouillon de plus ? */
    @Transactional(readOnly = true)
    public boolean mayDraft(PlayerIdentifier creator) {
        return Topic.mayDraft(requester(creator), drafts(creator));
    }

    private long drafts(PlayerIdentifier creator) {
        return topics.countByCreatorAndStatusAndOfficialFalse(Association.forId(creator), TopicStatus.DRAFT);
    }

    public void rename(TopicIdentifier id, PlayerIdentifier me, Language language, TopicName name) {
        edit(id, me, (topic, by) -> topic.rename(by, standing(topic), language, name, clock.instant()));
    }

    public void describe(TopicIdentifier id, PlayerIdentifier me, Language language, @Nullable TopicDescription description) {
        edit(id, me, (topic, by) -> topic.describe(by, standing(topic), language, description, clock.instant()));
    }

    public void categorize(TopicIdentifier id, PlayerIdentifier me, TopicCategory category) {
        edit(id, me, (topic, by) -> topic.categorize(by, standing(topic), category, clock.instant()));
    }

    public void changeBanner(TopicIdentifier id, PlayerIdentifier me, @Nullable String url) {
        edit(id, me, (topic, by) -> {
            requireOurs(url, topic.getBannerUrl());
            return topic.changeBanner(by, standing(topic), url, clock.instant());
        });
    }

    public void changePictogram(TopicIdentifier id, PlayerIdentifier me, @Nullable String url) {
        edit(id, me, (topic, by) -> {
            requireOurs(url, topic.getPictogramUrl());
            return topic.changePictogram(by, standing(topic), url, clock.instant());
        });
    }

    public void retitle(TopicIdentifier id, PlayerIdentifier me, Language language, Map<TitleTier, String> titles) {
        edit(id, me, (topic, by) -> topic.retitle(by, standing(topic), language, titles, clock.instant()));
    }

    /** Le nombre de sujets publiés se relit en {@code SERIALIZABLE} : deux publications simultanées ne dépassent pas le plan. */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void publish(TopicIdentifier id, PlayerIdentifier me) {
        edit(id, me, (topic, by) -> topic.publish(by, standing(topic), questions.playable(id), questions.counted(id), clock.instant()));
    }

    public void unpublish(TopicIdentifier id, PlayerIdentifier me) {
        edit(id, me, (topic, by) -> topic.unpublish(by, clock.instant()));
    }

    public void delete(TopicIdentifier id, PlayerIdentifier me) {
        Topic topic = topics.findById(id).orElseThrow(TopicService::notFound);
        topics.delete(topic.delete(requester(me)));
    }

    public void close(TopicIdentifier id, PlayerIdentifier me, ClosureReason reason) {
        edit(id, me, (topic, by) -> topic.close(by, reason, clock.instant()));
    }

    public void reopen(TopicIdentifier id, PlayerIdentifier me) {
        edit(id, me, (topic, by) -> topic.reopen(by, clock.instant()));
    }

    public void markOfficial(TopicIdentifier id, PlayerIdentifier me, boolean official) {
        edit(id, me, (topic, by) -> topic.markOfficial(by, official, clock.instant()));
    }

    void played(TopicIdentifier id) {
        topics.save(require(id).played());
    }

    @Transactional(readOnly = true)
    public Optional<Topic> find(TopicIdentifier id) {
        return topics.findById(id);
    }

    @Transactional(readOnly = true)
    public Map<TopicIdentifier, Topic> byId(Collection<TopicIdentifier> ids) {
        return topics.findByIdIn(ids).stream().collect(Collectors.toMap(Topic::getId, Function.identity()));
    }

    /** Une page des sujets publiés. */
    @Transactional(readOnly = true)
    public Page<Topic> catalog(TopicFilter filter, TopicOrder order, Pageable page) {
        return topics.findAll(filter.of(order), page);
    }

    /** Une page de tous les sujets, brouillons compris : pour le staff. */
    @Transactional(readOnly = true)
    public Page<Topic> moderated(StaffTopicFilter filter, TopicOrder order, Pageable page) {
        return topics.findAll(filter.of(order), page);
    }

    /** Les univers de ce que le filtre cherche, comptés sans son choix d'univers ; un univers sans sujet est absent. */
    @Transactional(readOnly = true)
    public Map<TopicCategory, Long> categories(TopicFilter filter) {
        return counted(filter.everyCategory().of(TopicOrder.NAME));
    }

    /** Comme pour un joueur, dans tous les sujets : un brouillon encore sans univers n'est pas compté. */
    @Transactional(readOnly = true)
    public Map<TopicCategory, Long> categories(StaffTopicFilter filter) {
        return counted(filter.everyCategory().of(TopicOrder.NAME)
                .and((topic, _, criteria) -> criteria.isNotNull(topic.get("category"))));
    }

    private Map<TopicCategory, Long> counted(Specification<Topic> filter) {
        List<Categorized> found = topics.findBy(filter, query -> query.as(Categorized.class).project("category").all());
        return found.stream().collect(Collectors.groupingBy(Categorized::getCategory, Collectors.counting()));
    }

    /** Le sujet, pour son atelier : refusé à qui n'est ni de l'équipe ni du staff. */
    @Transactional(readOnly = true)
    public Topic workshop(TopicIdentifier id, PlayerIdentifier me) {
        Topic topic = topics.findById(id).orElseThrow(TopicService::notFound);
        topic.requireReadable(requester(me));
        return topic;
    }

    /** Les sujets d'un joueur : ceux qu'il gère puis ceux où il est rédacteur, chacun du plus récemment modifié. */
    @Transactional(readOnly = true)
    public Page<Topic> memberships(PlayerIdentifier me, Pageable page) {
        return topics.memberships(Association.forId(me), page);
    }

    /** Le sujet publié qui porte ce nom dans une langue, sans accents ni casse. */
    @Transactional(readOnly = true)
    public Optional<Topic> publishedNamed(String name) {
        String wanted = SearchText.of(name);
        return topics.findByStatus(TopicStatus.PUBLISHED).stream()
                .filter(topic -> topic.getNames().values().stream().anyMatch(it -> SearchText.of(it.name()).equals(wanted)))
                .findFirst();
    }

    @Transactional(readOnly = true)
    public Requester requester(PlayerIdentifier player) {
        return creators.requester(player);
    }

    @Transactional(readOnly = true)
    public CreatorStanding standing(PlayerIdentifier creator) {
        return creators.standing(creator);
    }

    @Transactional(readOnly = true)
    public CreatorStanding standing(Topic topic) {
        return standing(topic.getCreator().getId());
    }

    /** L'équipe d'un sujet, vide s'il n'existe plus. */
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> team(TopicIdentifier id) {
        return topics.findById(id).map(Topic::team).orElse(List.of());
    }

    /** Ses sujets sont supprimés, il quitte les autres équipes, et ses questions chez les autres partent. */
    @ApplicationModuleListener
    void on(AccountDeleted event) {
        PlayerIdentifier player = new PlayerIdentifier(event.account().id());
        for (Topic topic : topics.findByMembersPlayer(Association.forId(player))) {
            if (topic.getCreator().pointsTo(player)) {
                topics.delete(topic.erase());
            } else {
                topics.save(topic.leave(player, clock.instant()));
            }
        }
        questions.erase(player);
    }

    private void requireOurs(@Nullable String url, @Nullable String current) {
        if (url != null && !url.equals(current)) {
            media.requireIssued(url);
        }
    }

    private Topic require(TopicIdentifier id) {
        return topics.findForChangeById(id).orElseThrow(TopicService::notFound);
    }

    private void edit(TopicIdentifier id, PlayerIdentifier me, BiFunction<Topic, Requester, Topic> change) {
        Requester by = requester(me);
        topics.save(change.apply(require(id), by));
    }

    static Problem notFound() {
        return new Problem(HttpStatus.NOT_FOUND, "urn:joutio:topic:notFound", "This topic does not exist");
    }

}
