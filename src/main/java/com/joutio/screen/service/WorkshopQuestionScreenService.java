package com.joutio.screen.service;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.QuestionCountItem;
import com.joutio.screen.view.QuestionEditorScreen;
import com.joutio.screen.view.WorkshopQuestionRow;
import com.joutio.screen.view.WorkshopQuestionSort;
import com.joutio.screen.view.WorkshopQuestionsScreen;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.QuestionContent;
import com.joutio.topic.valueobject.QuestionFilter;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.Wording;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Les questions d'un atelier : la liste et l'éditeur. Les droits viennent du sujet et de la question. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorkshopQuestionScreenService {

    private final TopicService topics;
    private final QuestionService questions;
    private final PlayerService players;

    public WorkshopQuestionsScreen questions(PlayerIdentifier me, QuestionFilter filter, TopicIdentifier id, WorkshopQuestionSort sort,
                                             int page, int size) {
        Topic topic = topics.workshop(id, me);
        Requester by = topics.requester(me);
        CreatorStanding standing = topics.standing(topic);
        boolean frozen = topic.frozen(standing);
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);

        SearchResponse<WorkshopQuestionRow> rows = SearchResponse.of(
                questions.workshop(me, filter, PageRequest.of(page, size, order(sort))),
                question -> new WorkshopQuestionRow(
                        question.getId(),
                        wording(question, language).text(),
                        question.getStatus(),
                        question.isTranslated(),
                        question.getOpenReports(),
                        question.getCreator().pointsTo(me),
                        question.actionsOf(by, topic, frozen)));
        return new WorkshopQuestionsScreen(
                topic.getStatus(),
                topic.actionsOf(by, frozen),
                new QuestionCountItem(questions.counted(id), standing.plan().getMaxQuestionsPerTopic()),
                rows);
    }

    public QuestionEditorScreen editor(PlayerIdentifier me, TopicIdentifier id, QuestionIdentifier questionId) {
        Topic topic = topics.workshop(id, me);
        Question question = questions.editor(id, questionId, me);
        boolean frozen = topic.frozen(topics.standing(topic));
        return new QuestionEditorScreen(
                question.getId(),
                QuestionContent.of(question.getWordings()),
                question.getCorrect(),
                question.getImageUrl(),
                question.getStatus(),
                question.getRejectionReason(),
                question.getSuspensionReason(),
                question.actionsOf(topics.requester(me), topic, frozen),
                frozen);
    }

    private static Sort order(WorkshopQuestionSort sort) {
        return switch (sort) {
            case RECENT -> Sort.by(Sort.Direction.DESC, "createdAt");
            case OLDEST -> Sort.by(Sort.Direction.ASC, "createdAt");
            case MOST_REPORTED -> Sort.by(Sort.Direction.DESC, "openReports");
            case ALPHABETICAL -> Sort.by(Sort.Direction.ASC, "textFr");
        };
    }

    private static Wording wording(Question question, Language language) {
        return Stream.concat(Stream.of(language, Language.FR), question.getWordings().keySet().stream())
                .filter(question.getWordings()::containsKey)
                .map(question.getWordings()::get)
                .findFirst()
                .orElseThrow();
    }
}
