package com.joutio.screen.web;

import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.game.valueobject.GameOutcome;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.HistoryScreenService;
import com.joutio.screen.view.HistoryScreen;
import com.joutio.screen.view.HistorySort;
import com.joutio.screen.view.MatchItem;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Toutes les parties. */
@RestController
@RequiredArgsConstructor
class HistoryScreenController {

    private final HistoryScreenService history;

    @GetMapping("/api/screens/history")
    HistoryScreen history(@RequestAttribute PlayerIdentifier me,
                          @RequestParam(defaultValue = "") @Size(max = 100) String q,
                          @RequestParam(required = false) @Nullable PlayerIdentifier opponentId,
                          @RequestParam(required = false) @Nullable TopicIdentifier topicId,
                          @RequestParam(required = false) MatchItem.@Nullable OpponentType opponentType,
                          @RequestParam(required = false) @Nullable GameOutcome outcome,
                          @RequestParam(defaultValue = "RECENT") HistorySort sort,
                          @RequestParam(defaultValue = "0") @Min(0) int page,
                          @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        Boolean human = opponentType == null ? null : opponentType == MatchItem.OpponentType.HUMAN;
        return history.of(me, q, new GameHistoryFilter(topicId, opponentId, human, outcome), sort, page, size);
    }
}
