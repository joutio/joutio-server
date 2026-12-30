package com.joutio.topic.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.event.QuestionReportedTooOften;
import com.joutio.topic.event.QuestionReportsCounted;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.modulith.events.ApplicationModuleListener;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.event.QuestionEvent;
import com.joutio.topic.event.QuestionEvent.QuestionApproved;
import com.joutio.topic.event.QuestionEvent.QuestionArchived;
import com.joutio.topic.event.QuestionEvent.QuestionDeleted;
import com.joutio.topic.event.QuestionEvent.QuestionReinstated;
import com.joutio.topic.event.QuestionEvent.QuestionRejected;
import com.joutio.topic.event.QuestionEvent.QuestionSuspended;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.Questions.TopicCount;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.valueobject.AnsweredQuestion;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.QuestionFilter;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.SuspensionReason;
import com.joutio.topic.valueobject.UnpublicationReason;
import com.joutio.topic.valueobject.Wording;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.hibernate.Hibernate;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Isolation;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class QuestionService {

    private final Questions questions;
    private static final Set<QuestionStatus> COUNTED = EnumSet.of(QuestionStatus.PENDING, QuestionStatus.APPROVED, QuestionStatus.SUSPENDED);

    private final Topics topics;
    private final CreatorService creators;
    private final Clock clock;

    /** La proposition d'un membre, en attente. Le nombre de places prises se relit en {@code SERIALIZABLE}. */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public QuestionIdentifier create(TopicIdentifier topic, PlayerIdentifier me, Map<Language, Wording> wordings, Choice correct,
                                     @Nullable String imageUrl) {
        Topic target = topics.findById(topic).orElseThrow(TopicService::notFound);
        QuestionIdentifier id = new QuestionIdentifier(UUID.randomUUID());
        Question question = new Question(id, topic, me, wordings, correct, imageUrl, clock.instant());
        questions.save(question.submit(creators.requester(me), target, standing(target), counted(topic)));
        return id;
    }

    public void reword(QuestionIdentifier id, PlayerIdentifier me, Language language, Wording wording) {
        change(id, me, (question, by, topic) -> question.reword(by, topic, standing(topic), language, wording, clock.instant()));
    }

    public void correct(QuestionIdentifier id, PlayerIdentifier me, Choice correct) {
        change(id, me, (question, by, topic) -> question.correct(by, topic, standing(topic), correct, clock.instant()));
    }

    public void illustrate(QuestionIdentifier id, PlayerIdentifier me, @Nullable String url) {
        change(id, me, (question, by, topic) -> question.illustrate(by, topic, standing(topic), url, clock.instant()));
    }

    public void approve(QuestionIdentifier id, PlayerIdentifier me) {
        change(id, me, (question, by, topic) -> question.approve(by, topic, clock.instant()));
    }

    public void reject(QuestionIdentifier id, PlayerIdentifier me, String reason) {
        change(id, me, (question, by, topic) -> question.reject(by, topic, reason, clock.instant()));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void resubmit(QuestionIdentifier id, PlayerIdentifier me) {
        change(id, me, (question, by, topic) -> question.resubmit(by, topic, standing(topic), counted(topic.getId()), clock.instant()));
    }

    /** Une suspension à la main. */
    public void suspend(QuestionIdentifier id, PlayerIdentifier me, @Nullable String note) {
        change(id, me, (question, by, topic) -> question.suspend(by, SuspensionReason.MANUAL, note, clock.instant()));
    }

    public void reinstate(QuestionIdentifier id, PlayerIdentifier me) {
        change(id, me, (question, by, topic) -> question.reinstate(by, topic, clock.instant()));
    }

    public void archive(QuestionIdentifier id, PlayerIdentifier me, @Nullable String note) {
        change(id, me, (question, by, topic) -> question.archive(by, topic, note, clock.instant()));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void restore(QuestionIdentifier id, PlayerIdentifier me) {
        change(id, me, (question, by, topic) -> question.restore(by, topic, standing(topic), counted(topic.getId()), clock.instant()));
    }

    public void delete(QuestionIdentifier id, PlayerIdentifier me) {
        Question question = require(id);
        questions.delete(question.delete(creators.requester(me), topicOf(question)));
    }

    /**
     * Les questions d'un sujet que ce lecteur voit : toutes s'il le gère, les siennes sinon. Le filtre porte le sujet.
     */
    @Transactional(readOnly = true)
    public Page<Question> workshop(PlayerIdentifier me, QuestionFilter filter, Pageable page) {
        Topic topic = topics.findById(Objects.requireNonNull(filter.topic())).orElseThrow(TopicService::notFound);
        Requester by = creators.requester(me);
        topic.requireReadable(by);
        QuestionFilter seen = topic.managedBy(by) ? filter : filter.writtenBy(me);
        return loaded(questions.findAll(seen.specification(), page));
    }

    /** La fiche d'une question de ce sujet. */
    @Transactional(readOnly = true)
    public Question editor(TopicIdentifier topic, QuestionIdentifier id, PlayerIdentifier me) {
        Question question = require(id);
        if (!question.getTopic().pointsTo(topic)) {
            throw Question.notFound();
        }
        question.requireReadable(creators.requester(me), topicOf(question));
        Hibernate.initialize(question.getWordings());
        return question;
    }

    @Transactional(readOnly = true)
    public Optional<Question> find(QuestionIdentifier id) {
        return questions.findById(id).map(QuestionService::initialized);
    }

    /** Les questions de ces identifiants qui existent encore. */
    @Transactional(readOnly = true)
    public Map<QuestionIdentifier, Question> byId(Collection<QuestionIdentifier> ids) {
        return questions.findByIdIn(ids).stream().map(QuestionService::initialized)
                .collect(Collectors.toMap(Question::getId, Function.identity()));
    }

    @Transactional(readOnly = true)
    public Set<QuestionIdentifier> identifiers(QuestionStatus status) {
        return questions.findByStatus(status).stream().map(Question::getId).collect(Collectors.toSet());
    }

    /** Le nombre de questions de ce statut, tous sujets. */
    @Transactional(readOnly = true)
    public long count(QuestionStatus status) {
        return questions.countByStatus(status);
    }

    /** Les questions de ce statut qu'un joueur a proposées à ce sujet. */
    @Transactional(readOnly = true)
    public long written(TopicIdentifier topic, PlayerIdentifier player, QuestionStatus status) {
        return questions.countByTopicAndCreatorAndStatus(Association.forId(topic), Association.forId(player), status);
    }

    /** Les questions d'un sujet qui attendent une validation. */
    @Transactional(readOnly = true)
    public long pending(TopicIdentifier topic) {
        return questions.countByTopicAndStatusIn(Association.forId(topic), EnumSet.of(QuestionStatus.PENDING));
    }

    /** Les questions de ces sujets qui attendent une validation, comptées en une lecture. */
    @Transactional(readOnly = true)
    public long pending(Collection<TopicIdentifier> topics) {
        return questions.countByTopicInAndStatus(topics.stream().map(Association::<Topic, TopicIdentifier>forId).toList(), QuestionStatus.PENDING);
    }

    @ApplicationModuleListener
    void on(QuestionReportsCounted event) {
        questions.findById(event.question()).ifPresent(it -> questions.save(it.countReports(event.open(), event.revision())));
    }

    @ApplicationModuleListener
    void on(QuestionReportedTooOften event) {
        questions.findById(event.question()).ifPresent(it ->
                questions.save(it.suspendReported(new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), event.note(), event.reportedAt(), clock.instant())));
    }

    /**
     * Un sujet publié garde toujours de quoi jouer. Dans la même transaction que la question retirée : un conflit rejoue la
     * demande entière, jamais cette seule réaction, qui condamnerait la transaction.
     */
    @DomainEventHandler
    @Retryable(maxRetries = 0)
    void on(QuestionEvent event) {
        switch (event) {
            case QuestionSuspended _ -> removed(event.topic(), true);
            case QuestionArchived archived -> removed(event.topic(), archived.approved());
            case QuestionDeleted deleted -> removed(event.topic(), deleted.approved());
            case QuestionRejected rejected when rejected.approved() -> refresh(event.topic());
            case QuestionApproved _, QuestionReinstated _ -> refresh(event.topic());
            default -> { }
        }
    }

    /**
     * Les questions d'un compte supprimé. Un sujet qui ne pourra plus se jouer est dépublié pour cette raison avant
     * qu'elles partent.
     */
    @Retryable(maxRetries = 0)
    void erase(PlayerIdentifier author) {
        Map<TopicIdentifier, List<Question>> written = questions.findByCreator(Association.forId(author)).stream()
                .collect(Collectors.groupingBy(it -> it.getTopic().getId()));
        written.forEach((id, mine) -> {
            Set<QuestionIdentifier> leaving = mine.stream().map(Question::getId).collect(Collectors.toSet());
            topics.findForChangeById(id).ifPresent(topic ->
                    topics.save(topic.keepPlayable(playable(approved(id).filter(it -> !leaving.contains(it.getId())).toList()),
                            UnpublicationReason.ACCOUNT_DELETION, clock.instant())));
            mine.forEach(it -> questions.delete(it.erase()));
        });
    }

    /**
     * Tire les questions d'une partie : approuvées, écrites dans toutes les langues demandées. D'abord celles que les joueurs n'ont
     * jamais eues, puis celles de la difficulté visée, puis celles dont on ne sait rien, puis les autres ; au hasard à chaque rang.
     */
    @Transactional(readOnly = true)
    public List<Question> draw(TopicIdentifier topic, Collection<Language> languages, Difficulty target, Collection<QuestionIdentifier> played) {
        if (topics.findById(topic).filter(Topic::published).isEmpty()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:unavailable", "This topic cannot be played");
        }
        List<Question> candidates = new ArrayList<>(approved(topic).filter(it -> it.covers(languages)).toList());
        Collections.shuffle(candidates);
        candidates.sort(Comparator.comparing((Question it) -> played.contains(it.getId()))
                .thenComparing(it -> it.getDifficulty() != target)
                .thenComparing(it -> it.getDifficulty() != null));
        return candidates.stream().limit(Topic.PLAYABLE).toList();
    }

    /** Une partie se joue dans une langue : on compte celle qui a le plus de questions approuvées. */
    @Transactional(readOnly = true)
    public long playable(TopicIdentifier topic) {
        return playable(approved(topic).toList());
    }

    /** Combien de questions approuvées sont écrites dans toutes ces langues. */
    @Transactional(readOnly = true)
    public long playable(TopicIdentifier topic, Collection<Language> languages) {
        return approved(topic).filter(it -> it.covers(languages)).count();
    }

    /** Les questions qui occupent une place dans le plafond d'un sujet : ni les archivées ni les rejetées. */
    @Transactional(readOnly = true)
    public long counted(TopicIdentifier topic) {
        return questions.countByTopicAndStatusIn(Association.forId(topic), COUNTED);
    }

    @Transactional(readOnly = true)
    public long approvedCount(TopicIdentifier topic) {
        return questions.countByTopicAndStatusIn(Association.forId(topic), EnumSet.of(QuestionStatus.APPROVED));
    }

    /** Les questions de ces sujets qui attendent une validation, comptées en une lecture ; un sujet qui n'en a pas est absent. */
    @Transactional(readOnly = true)
    public Map<TopicIdentifier, Long> pendingCounts(Collection<TopicIdentifier> topics) {
        return counts(topics, QuestionStatus.PENDING);
    }

    private Map<TopicIdentifier, Long> counts(Collection<TopicIdentifier> topics, QuestionStatus status) {
        return questions.countByTopic(topics.stream().map(Association::<Topic, TopicIdentifier>forId).toList(), status).stream()
                .collect(Collectors.toMap(it -> it.getTopic().getId(), TopicCount::getQuestions));
    }

    /** Les questions partent avec leur sujet. */
    @DomainEventHandler
    void on(TopicDeleted event) {
        questions.findByTopic(Association.forId(event.topic())).forEach(questions::delete);
    }

    /** Une question supprimée depuis le début de la partie n'a plus rien à compter. */
    void answered(AnsweredQuestion answered) {
        questions.findById(answered.question()).ifPresent(it -> questions.save(it.answered(answered.answers(), answered.correctAnswers())));
    }

    private Stream<Question> approved(TopicIdentifier topic) {
        return questions.findByTopicAndStatus(Association.forId(topic), QuestionStatus.APPROVED).stream();
    }

    private static long playable(List<Question> approved) {
        return Stream.of(Language.values()).mapToLong(language -> approved.stream().filter(it -> it.covers(List.of(language))).count()).max().orElse(0);
    }

    private void removed(TopicIdentifier id, boolean approved) {
        topics.findForChangeById(id).ifPresent(topic -> {
            if (approved) {
                topic.refreshed(clock.instant());
            }
            topics.save(topic.keepPlayable(playable(id), UnpublicationReason.NOT_ENOUGH_QUESTIONS, clock.instant()));
        });
    }

    private void refresh(TopicIdentifier id) {
        topics.findForChangeById(id).ifPresent(topic -> topics.save(topic.refreshed(clock.instant())));
    }

    private static Question initialized(Question question) {
        Hibernate.initialize(question.getWordings());
        return question;
    }

    private Question require(QuestionIdentifier id) {
        return questions.findById(id).orElseThrow(Question::notFound);
    }

    private Topic topicOf(Question question) {
        return topics.findById(question.getTopic().getId()).orElseThrow(TopicService::notFound);
    }

    private CreatorStanding standing(Topic topic) {
        return creators.standing(topic.getCreator().getId());
    }

    private void change(QuestionIdentifier id, PlayerIdentifier me, Change change) {
        Question question = require(id);
        questions.save(change.apply(question, creators.requester(me), topicOf(question)));
    }

    /** Les énoncés sont lus hors de la transaction. */
    private static Page<Question> loaded(Page<Question> page) {
        page.forEach(it -> Hibernate.initialize(it.getWordings()));
        return page;
    }

    private interface Change {
        Question apply(Question question, Requester by, Topic topic);
    }
}
