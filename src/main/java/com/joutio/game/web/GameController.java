package com.joutio.game.web;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.topic.valueobject.Choice;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/games/{gameId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class GameController {

    private final GameService games;

    @PutMapping("/rounds/{round}/answer")
    void answer(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId, @PathVariable @Min(1) @Max(7) int round,
                @RequestBody @Valid AnswerQuestionRequest answer) {
        games.answer(gameId, me, round, answer.choice(), answer.clientElapsedMs());
    }

    @PutMapping("/ready")
    void ready(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId) {
        games.ready(gameId, me);
    }

    @PutMapping("/forfeit")
    void forfeit(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId) {
        games.forfeit(gameId, me);
    }

    record AnswerQuestionRequest(@NotNull Choice choice, @Nullable @PositiveOrZero Long clientElapsedMs) {}
}
