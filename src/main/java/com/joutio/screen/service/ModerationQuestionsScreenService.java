package com.joutio.screen.service;

import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.moderation.entity.QuestionReport;
import com.joutio.moderation.service.QuestionReportService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.ReasonCountItem;
import com.joutio.screen.view.ReportHistoryItem;
import com.joutio.screen.view.ReportedContentItem;
import com.joutio.screen.view.StaffQuestionScreen;
import com.joutio.screen.view.StaffReportItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.screen.view.WorkshopQuestionView;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.problem.QuestionProblem.QuestionNotFound;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Le dossier d'une question signalée, de n'importe quel sujet. Le staff seul y lit qui a signalé. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ModerationQuestionsScreenService {

    private final TopicService topics;
    private final QuestionService questions;
    private final QuestionReportService reports;
    private final PlayerService players;
    private final PlayerCardService cards;

    public StaffQuestionScreen question(PlayerIdentifier me, QuestionIdentifier id) {
        Question question = questions.find(id).orElseThrow(QuestionNotFound::new);
        Topic topic = topics.find(question.getTopic().getId()).orElseThrow(QuestionNotFound::new);
        Language language = language(me);
        List<QuestionReport> all = reports.find(id).map(ReportedQuestion::newestFirst).orElse(List.of());
        List<QuestionReport> open = all.stream().filter(QuestionReport::isOpen).toList();
        List<QuestionReport> ordered = Stream.concat(open.stream(), all.stream().filter(it -> !it.isOpen())).toList();
        Map<PlayerIdentifier, PlayerCard> reporters = cards.of(all.stream().map(it -> it.getReporter().getId()).distinct().toList());
        return new StaffQuestionScreen(
                TopicItem.of(topic, language),
                reports.open(topic.getId()).stream().map(it -> it.getQuestion().getId()).toList(),
                view(question, language),
                question.getCorrect(),
                question.getStatus(),
                question.actionsOf(topics.requester(me), topic, topic.frozen(topics.standing(topic))),
                ordered.stream().findFirst().map(it -> ReportedContentItem.of(question, it)).orElse(null),
                ordered.stream().map(it -> StaffReportItem.of(it, reporters.get(it.getReporter().getId()))).toList(),
                ReasonCountItem.of(open),
                ReportHistoryItem.of(all));
    }

    private static WorkshopQuestionView view(Question question, Language language) {
        return WorkshopQuestionView.of(question.getId(), question.getWordings(), question.getImageUrl(), language);
    }

    private Language language(PlayerIdentifier me) {
        return players.find(me).map(Player::getLanguage).orElse(Language.FR);
    }
}
