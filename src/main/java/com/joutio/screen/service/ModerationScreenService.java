package com.joutio.screen.service;

import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.jspecify.annotations.Nullable;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.exception.Problem;
import org.springframework.http.HttpStatus;
import java.util.List;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.moderation.entity.QuestionReport;
import com.joutio.moderation.service.QuestionReportService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.service.PlayerService;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.QuestionFilter;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.Requester;
import com.joutio.screen.view.ModerationQuestionItem;
import com.joutio.screen.view.ModerationScreen;
import com.joutio.screen.view.ModerationSort;
import com.joutio.screen.view.OpenReportItem;
import com.joutio.screen.view.QuestionReportsScreen;
import com.joutio.screen.view.ReasonCountItem;
import com.joutio.screen.view.ReportHistoryItem;
import com.joutio.screen.view.ReportedContentItem;
import com.joutio.screen.view.ReportedQuestionItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.screen.view.WorkshopQuestionView;
import java.util.Optional;

/** La modération d'un atelier, réservée à qui gère le sujet. L'équipe n'y lit jamais qui a signalé. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ModerationScreenService {

    /** La file des questions signalées n'en montre pas davantage. */
    private static final int REPORTED = 100;

    private final TopicService topics;
    private final QuestionService questions;
    private final QuestionReportService reports;
    private final PlayerService players;

    public ModerationScreen moderation(PlayerIdentifier me, TopicIdentifier id, ModerationSort sort, int page, int size) {
        Topic topic = managed(me, id);
        Requester by = topics.requester(me);
        boolean frozen = topic.frozen(topics.standing(topic));
        Language language = language(me);
        boolean recent = sort == ModerationSort.RECENT;
        QuestionFilter pending = new QuestionFilter(id, null, null, QuestionStatus.PENDING, null, null);
        SearchResponse<ModerationQuestionItem> waiting = SearchResponse.of(
                questions.workshop(me, pending, PageRequest.of(page, size, Sort.by(recent ? Sort.Direction.DESC : Sort.Direction.ASC, "createdAt"))),
                question -> new ModerationQuestionItem(view(question, language), question.getCorrect(),
                        question.getCreator().pointsTo(me), question.actionsOf(by, topic, frozen)));
        List<ReportedQuestion> open = reports.open(id);
        List<ReportedQuestionItem> reported = (recent ? open : open.reversed()).stream()
                .limit(REPORTED)
                .flatMap(it -> questions.find(it.getQuestion().getId()).stream()
                        .map(question -> new ReportedQuestionItem(question.getId(), view(question, language).text(),
                                question.getStatus() == QuestionStatus.SUSPENDED, it.open(), ReasonCountItem.of(it.openReports()))))
                .toList();
        return new ModerationScreen(waiting, reported);
    }

    public QuestionReportsScreen reports(PlayerIdentifier me, TopicIdentifier topicId, QuestionIdentifier questionId) {
        return screen(me, topicId, questionId, null);
    }

    /** L'écran de la question de ce signalement, le signalement mis en avant : le lien d'une notification. */
    public QuestionReportsScreen report(PlayerIdentifier me, QuestionReportIdentifier report) {
        ReportedQuestion reported = reports.containing(report).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:question:reportNotFound", "This report does not exist"));
        return screen(me, reported.getTopic().getId(), reported.getQuestion().getId(), report);
    }

    private QuestionReportsScreen screen(PlayerIdentifier me, TopicIdentifier topicId, QuestionIdentifier questionId,
                                         @Nullable QuestionReportIdentifier highlight) {
        Topic topic = managed(me, topicId);
        Question question = questions.find(questionId)
                .filter(it -> it.getTopic().pointsTo(topicId))
                .orElseThrow(Question::notFound);
        Language language = language(me);
        Optional<ReportedQuestion> reported = reports.find(questionId);
        List<QuestionReport> all = reported.map(ReportedQuestion::newestFirst).orElse(List.of());
        List<QuestionReport> open = reported.map(ReportedQuestion::openReports).orElse(List.of());
        Optional<QuestionReport> compared = highlight == null
                ? open.stream().findFirst()
                : all.stream().filter(it -> it.getId().equals(highlight)).findFirst();
        return new QuestionReportsScreen(
                TopicItem.of(topic, language),
                reports.open(topicId).stream().map(it -> it.getQuestion().getId()).toList(),
                view(question, language),
                question.getCorrect(),
                question.getStatus() == QuestionStatus.SUSPENDED,
                compared.map(it -> ReportedContentItem.of(question, it)).orElse(null),
                open.stream()
                        .map(it -> new OpenReportItem(it.getId(), it.getReasons(), it.getComment(), it.getLanguage(), it.getReportedAt()))
                        .toList(),
                ReasonCountItem.of(open),
                ReportHistoryItem.of(all),
                highlight);
    }

    private Topic managed(PlayerIdentifier me, TopicIdentifier id) {
        Topic topic = topics.workshop(id, me);
        if (!topic.managedBy(topics.requester(me))) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:topic:notOwner", "The player's role in the topic team does not allow this action");
        }
        return topic;
    }

    private static WorkshopQuestionView view(Question question, Language language) {
        return WorkshopQuestionView.of(question.getId(), question.getWordings(), question.getImageUrl(), language);
    }

    private Language language(PlayerIdentifier me) {
        return players.find(me).map(Player::getLanguage).orElse(Language.FR);
    }
}
