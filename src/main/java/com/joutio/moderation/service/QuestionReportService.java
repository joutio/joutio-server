package com.joutio.moderation.service;

import com.joutio.identity.identifier.AccountIdentifier;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;
import com.joutio.topic.aggregate.Topic;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import com.joutio.shared.exception.Problem;
import org.springframework.http.HttpStatus;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.game.aggregate.Game;
import com.joutio.game.entity.Round;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.repository.ReportedQuestions;
import com.joutio.moderation.repository.ReportedQuestions.TopicCount;
import com.joutio.moderation.valueobject.PlayedQuestion;
import com.joutio.moderation.valueobject.QuestionReportReasons;
import com.joutio.moderation.valueobject.ReportComment;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.event.QuestionEvent.QuestionDeleted;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class QuestionReportService {

    /** Au-delà, un signalement ne compte plus pour la suspension. */
    private static final Duration WINDOW = Duration.ofDays(7);
    private static final String QUESTION_DELETED = "QUESTION_DELETED";

    private final ReportedQuestions reportedQuestions;
    private final QuestionService questions;
    private final TopicService topics;
    private final GameService games;
    private final Clock clock;

    /** Depuis la revue d'une partie finie que le joueur a jouée ; le signalement garde la question telle que jouée. */
    public void report(PlayerIdentifier reporter, QuestionIdentifier id, GameIdentifier gameId, QuestionReportReasons reasons,
                       @Nullable ReportComment comment, Language language) {
        Question question = questions.find(id).orElseThrow(Question::notFound);
        PlayedQuestion played = played(reporter, id, gameId, language);
        ReportedQuestion reported = reportedQuestions.findByQuestion(Association.forId(id))
                .orElseGet(() -> new ReportedQuestion(id, question.getTopic().getId(), question.getCreator().getId()));
        Instant now = clock.instant();
        Instant window = now.minus(WINDOW);
        Instant countedFrom = window.isAfter(question.countedFrom()) ? window : question.countedFrom();
        reportedQuestions.save(reported.report(reporter, played, reasons, comment, countedFrom, now));
    }

    /** Un gestionnaire du sujet, ou le staff, clôt d'un coup tous les signalements ouverts. */
    public void close(QuestionIdentifier id, PlayerIdentifier me, ReportOutcome outcome, @Nullable String note) {
        Question question = questions.find(id).orElseThrow(Question::notFound);
        boolean manager = topics.find(question.getTopic().getId()).filter(it -> it.managedBy(topics.requester(me))).isPresent();
        if (!manager) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:topic:notOwner", "The player's role in the topic team does not allow this action");
        }
        reportedQuestions.findByQuestion(Association.forId(id))
                .ifPresent(it -> reportedQuestions.save(it.close(outcome, me, note, clock.instant())));
    }

    @Transactional(readOnly = true)
    public Optional<ReportedQuestion> find(QuestionIdentifier question) {
        return reportedQuestions.findByQuestion(Association.forId(question)).map(QuestionReportService::initialized);
    }

    /** La question signalée qui porte ce signalement. */
    @Transactional(readOnly = true)
    public Optional<ReportedQuestion> containing(QuestionReportIdentifier report) {
        return reportedQuestions.findByReport(report).map(QuestionReportService::initialized);
    }

    /** La file d'un sujet : ses questions qui ont un signalement ouvert, la plus récemment signalée d'abord. */
    @Transactional(readOnly = true)
    public List<ReportedQuestion> open(TopicIdentifier topic) {
        return reportedQuestions.findByTopic(Association.forId(topic)).stream()
                .filter(it -> it.open() > 0)
                .sorted((a, b) -> b.openReports().getFirst().getReportedAt().compareTo(a.openReports().getFirst().getReportedAt()))
                .map(QuestionReportService::initialized)
                .toList();
    }

    /** Combien de questions de ces sujets ont un signalement ouvert. */
    @Transactional(readOnly = true)
    public long openCount(Collection<TopicIdentifier> topics) {
        return reportedQuestions.findByTopicIn(topics.stream().map(Association::<Topic, TopicIdentifier>forId).toList()).stream()
                .filter(it -> it.open() > 0)
                .count();
    }

    /** Les sujets qui ont des questions signalées à traiter, et combien, comptées en une lecture. */
    @Transactional(readOnly = true)
    public Map<TopicIdentifier, Long> openCounts() {
        return reportedQuestions.countByTopic(ReportStatus.OPEN).stream()
                .collect(Collectors.toMap(it -> it.getTopic().getId(), TopicCount::getQuestions));
    }

    /** Ses signalements sont effacés, et ceux des questions qu'il avait écrites. */
    @ApplicationModuleListener
    void on(AccountDeleted event) {
        PlayerIdentifier player = new PlayerIdentifier(event.account().id());
        reportedQuestions.findByAuthor(Association.forId(player)).forEach(reportedQuestions::delete);
        reportedQuestions.findByReporter(Association.forId(player))
                .stream()
                .filter(it -> it.getAuthor() == null || !it.getAuthor().pointsTo(player))
                .forEach(it -> reportedQuestions.save(it.erase(player)));
    }

    @ApplicationModuleListener
    void on(QuestionDeleted event) {
        reportedQuestions.findByQuestion(Association.forId(event.question())).ifPresent(this::resolveAsDeleted);
    }

    /** Les questions d'un sujet partent avec lui, sans événement de suppression. */
    @ApplicationModuleListener
    void on(TopicDeleted event) {
        reportedQuestions.findByTopic(Association.forId(event.topic())).forEach(this::resolveAsDeleted);
    }

    private void resolveAsDeleted(ReportedQuestion reported) {
        reportedQuestions.save(reported.close(ReportOutcome.RESOLVED, new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), QUESTION_DELETED, clock.instant()));
    }

    private PlayedQuestion played(PlayerIdentifier reporter, QuestionIdentifier question, GameIdentifier gameId, Language language) {
        Game game = games.find(gameId)
                .filter(it -> it.getStatus() == GameStatus.FINISHED && it.players().contains(reporter))
                .orElseThrow(QuestionReportService::notAllowed);
        Round round = game.getRounds().stream()
                .filter(it -> it.getQuestion().pointsTo(question))
                .findFirst()
                .orElseThrow(QuestionReportService::notAllowed);
        Map<Language, Wording> wordings = round.getWordings();
        Language read = wordings.containsKey(language) ? language : wordings.containsKey(Language.FR) ? Language.FR : wordings.keySet().iterator().next();
        Wording wording = wordings.get(read);
        return new PlayedQuestion(gameId, read, wording.text(),
                Map.of(Choice.A, wording.a(), Choice.B, wording.b(), Choice.C, wording.c(), Choice.D, wording.d()),
                round.getCorrect(), round.getImageUrl());
    }

    private static Problem notAllowed() {
        return new Problem(HttpStatus.FORBIDDEN, "urn:joutio:question:reportNotAllowed", "Only a question played in a finished game can be reported");
    }

    /** Les signalements sont lus hors de la transaction. */
    private static ReportedQuestion initialized(ReportedQuestion reported) {
        reported.getReports().forEach(it -> {
            Hibernate.initialize(it.getReasons());
            Hibernate.initialize(it.getPlayedAnswers());
        });
        return reported;
    }
}
