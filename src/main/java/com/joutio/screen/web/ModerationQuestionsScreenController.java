package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ModerationQuestionsScreenService;
import com.joutio.screen.view.StaffQuestionScreen;
import com.joutio.topic.identifier.QuestionIdentifier;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** Le dossier d'une question signalée, dans les apps, relu au signal {@code MODERATION}. */
@RestController
@RequiredArgsConstructor
class ModerationQuestionsScreenController {

    private final ModerationQuestionsScreenService screens;

    @GetMapping("/api/admin/screens/questions/{questionId}")
    StaffQuestionScreen staffQuestion(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId) {
        return screens.question(me, questionId);
    }
}
