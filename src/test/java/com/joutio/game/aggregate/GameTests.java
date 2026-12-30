package com.joutio.game.aggregate;

import static com.joutio.game.GameFixtures.ADA;
import static com.joutio.game.GameFixtures.BOB;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.game.GameFixtures;
import com.joutio.game.entity.Round;
import com.joutio.game.valueobject.GameOutcome;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.valueobject.Answer;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.AnsweredQuestion;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.Wording;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.topic.valueobject.Choice;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.game.valueobject.Seat;
import com.joutio.shared.exception.Problem;
import java.time.Duration;
import java.time.Instant;
import java.util.Random;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class GameTests {

    Instant now = Instant.parse("2027-01-01T10:00:00Z");

    /** Une partie dont les joueurs sont prêts : sa première manche a son heure. */
    Game game(@Nullable BotDifficulty bot) {
        return ready(created(bot));
    }

    Game ready(Game game) {
        game.ready(ADA, now);
        game.ready(BOB, now);
        return game;
    }

    Game created(@Nullable BotDifficulty bot) {
        return new Game(GameFixtures.PLAYED, new Opponents(ADA, BOB, 1200, 1300, bot), GameFixtures.questions(), new Random(7), now);
    }

    /** Avance jusqu'à l'instant où l'étape suivante est due, puis la fait. */
    void step(Game game) {
        now = game.getNextStepAt();
        game.advance(now);
    }

    void reveal(Game game) {
        while (game.getRounds().get(game.getCurrentRound() - 1).getStatus() != RoundStatus.ANSWERABLE) {
            step(game);
        }
    }

    @Test
    void playsSevenRoundsAndTheBestScoreWins() {
        Game game = game(null);
        for (int round = 1; round <= 7; round++) {
            reveal(game);
            now = now.plusMillis(2500);
            game.answer(ADA, round, Choice.A, 2400L, now);
            game.answer(BOB, round, Choice.B, 2400L, now);
        }
        assertThat(game.getStatus()).isEqualTo(GameStatus.FINISHED);
        assertThat(game.score(Seat.FIRST)).isEqualTo(6 * 18 + 38);
        assertThat(game.score(Seat.SECOND)).isZero();
        assertThat(game.getWinner().pointsTo(ADA)).isTrue();
        assertThat(game.getNextStepAt()).isNull();
    }

    @Test
    void theOutcomeIsReadFromTheSideOfEachPlayer() {
        Game running = game(null);
        assertThat(running.outcomeFor(ADA)).isEqualTo(GameOutcome.IN_PROGRESS);
        running.forfeit(BOB, now);
        assertThat(running.outcomeFor(ADA)).isEqualTo(GameOutcome.WIN);
        assertThat(running.outcomeFor(BOB)).isEqualTo(GameOutcome.LOSS);
        assertThat(game(null).cancel(CancelReason.GAME_STALLED, now).outcomeFor(ADA)).isEqualTo(GameOutcome.CANCELLED);
        Game unanswered = game(null);
        while (unanswered.getNextStepAt() != null) {
            step(unanswered);
        }
        assertThat(unanswered.outcomeFor(BOB)).isEqualTo(GameOutcome.DRAW);
    }

    @Test
    void theFirstRoundIsScheduledOnceBothPlayersAreReady() {
        Game game = created(null);
        game.ready(ADA, now.plusSeconds(1));
        game.ready(ADA, now.plusSeconds(2));
        assertThat(game.getRounds().getFirst().getIntroAt()).isNull();
        assertThat(game.getNextStepAt()).isEqualTo(now.plusSeconds(5));
        game.ready(BOB, now.plusSeconds(3));
        assertThat(game.getRounds().getFirst().getIntroAt()).isEqualTo(now.plusMillis(4400));
        assertThat(game.getNextStepAt()).isEqualTo(now.plusMillis(4400));
    }

    @Test
    void againstTheBotOnlyThePlayerHasToBeReady() {
        Game game = created(BotDifficulty.values()[0]);
        game.ready(ADA, now.plusSeconds(1));
        assertThat(game.getNextStepAt()).isEqualTo(now.plusMillis(2400));
    }

    @Test
    void aGameWhoseSecondPlayerNeverGetsReadyIsCancelled() {
        Game game = created(null);
        game.ready(ADA, now.plusSeconds(1));
        step(game);
        assertThat(game.getStatus()).isEqualTo(GameStatus.CANCELED);
        assertThat(game.getCancelReason()).isEqualTo(CancelReason.PLAYERS_NOT_READY);
        assertThat(game.getNextStepAt()).isNull();
        assertThat(game.ready(Seat.FIRST)).isTrue();
        game.ready(BOB, now);
        assertThat(game.ready(Seat.SECOND)).isFalse();
    }

    @Test
    void theLastRoundIsWorthTwiceTheBasePoints() {
        assertThat(game(null).getRounds()).extracting(Round::basePoints).containsExactly(10, 10, 10, 10, 10, 10, 20);
    }

    @Test
    void aGameNobodyAnswersEndsInADraw() {
        Game game = game(null);
        while (game.getNextStepAt() != null) {
            step(game);
        }
        assertThat(game.getStatus()).isEqualTo(GameStatus.FINISHED);
        assertThat(game.getWinner()).isNull();
        assertThat(Duration.between(game.getCreatedAt(), game.getEndedAt())).isLessThan(Duration.ofMinutes(3));
    }

    @Test
    void aRepeatedAnswerChangesNothingEvenOnceTheRoundIsClosed() {
        Game game = game(null);
        reveal(game);
        game.answer(ADA, 1, Choice.A, 900L, now.plusSeconds(1));
        game.answer(ADA, 1, Choice.B, 900L, now.plusSeconds(1));
        game.answer(BOB, 1, Choice.A, 900L, now.plusSeconds(2));
        assertThat(game.getCurrentRound()).isEqualTo(2);
        game.answer(ADA, 1, Choice.B, 900L, now.plusSeconds(3));
        assertThat(game.score(Seat.FIRST)).isEqualTo(20);
    }

    @Test
    void anAnswerIsAcceptedUntilTheEndOfTheGraceAndRefusedAfter() {
        Game game = game(null);
        reveal(game);
        Instant deadline = game.getRounds().getFirst().getAnswerDeadlineAt();
        game.answer(ADA, 1, Choice.A, 10_800L, deadline.plusMillis(1000));
        assertThat(game.score(Seat.FIRST)).isEqualTo(10);
        assertThatThrownBy(() -> game.answer(BOB, 1, Choice.A, 10_800L, deadline.plusMillis(1001))).isInstanceOf(Problem.class);
        assertThatThrownBy(() -> game.answer(BOB, 1, Choice.A, null, deadline.plusMillis(1))).isInstanceOf(Problem.class);
    }

    @Test
    void aClientCannotClaimAnImpossibleTime() {
        Game game = game(null);
        reveal(game);
        game.answer(ADA, 1, Choice.A, 0L, now.plusMillis(4000));
        game.answer(BOB, 1, Choice.A, 9000L, now.plusMillis(4000));
        assertThat(game.getRounds().getFirst().getAnswers().get(Seat.FIRST).timeMs()).isEqualTo(250);
        assertThat(game.getRounds().getFirst().getAnswers().get(Seat.SECOND).timeMs()).isEqualTo(4000);
    }

    @Test
    void advancingTooEarlyOrTwiceChangesNothing() {
        Game game = game(null);
        game.advance(game.getNextStepAt().minusMillis(1));
        assertThat(game.getRounds().getFirst().getStatus()).isEqualTo(RoundStatus.CREATED);
        Instant due = game.getNextStepAt();
        game.advance(due).advance(due);
        assertThat(game.getRounds().getFirst().getStatus()).isEqualTo(RoundStatus.ANNOUNCED);
    }

    @Test
    void eachRoundIsAnnouncedBeforeItsQuestionAtTheInstantsGivenAhead() {
        Game game = game(null);
        Round first = game.getRounds().getFirst();
        assertThat(Duration.between(now, first.getIntroAt())).isEqualTo(Duration.ofMillis(1400));
        assertThat(Duration.between(first.getIntroAt(), first.getShownAt())).isEqualTo(Duration.ofMillis(2400));
        step(game);
        assertThat(first.getStatus()).isEqualTo(RoundStatus.ANNOUNCED);
        step(game);
        assertThat(first.getStatus()).isEqualTo(RoundStatus.QUESTION_SHOWN);
        reveal(game);
        game.answer(ADA, 1, Choice.A, 900L, now.plusSeconds(1));
        game.answer(BOB, 1, Choice.A, 900L, now.plusSeconds(1));
        Round second = game.getRounds().get(1);
        assertThat(Duration.between(first.getClosedAt(), second.getIntroAt())).isEqualTo(Duration.ofMillis(2500));
        assertThat(game.getNextStepAt()).isEqualTo(second.getIntroAt());
    }

    @Test
    void aRoundCutByTheServerIsPlayedAgainAndKeepsTheAnswersGiven() {
        Game game = game(null);
        reveal(game);
        game.answer(ADA, 1, Choice.A, 900L, now.plusSeconds(1));
        game.advance(game.getNextStepAt().plusSeconds(20));
        assertThat(game.getCurrentRound()).isEqualTo(1);
        assertThat(game.getRounds().getFirst().getStatus()).isEqualTo(RoundStatus.QUESTION_SHOWN);
        assertThat(game.score(Seat.FIRST)).isEqualTo(20);
    }

    @Test
    void aGameCutForMoreThanNinetySecondsIsCancelled() {
        Game game = game(null);
        reveal(game);
        game.advance(game.getNextStepAt().plusSeconds(91));
        assertThat(game.getStatus()).isEqualTo(GameStatus.CANCELED);
        assertThat(game.getCancelReason()).isEqualTo(CancelReason.GAME_STALLED);
    }

    @Test
    void theBotAnswersInItsWindow() {
        Game game = game(BotDifficulty.NORMAL);
        reveal(game);
        Instant revealed = now;
        step(game);
        assertThat(game.getRounds().getFirst().getAnswers()).containsOnlyKeys(Seat.SECOND);
        assertThat(Duration.between(revealed, now).toMillis()).isBetween(2000L, 5200L);
    }

    @Test
    void theOpponentWinsAForfeitOnlyOnce() {
        Game game = game(null);
        game.forfeit(ADA, now).forfeit(ADA, now);
        assertThat(game.getWinner().pointsTo(BOB)).isTrue();
        assertThatThrownBy(() -> game.forfeit(BOB, now)).isInstanceOf(Problem.class);
    }

    @Test
    void aGameNeedsSevenQuestions() {
        assertThatThrownBy(() -> new Game(GameFixtures.PLAYED, GameFixtures.opponents(ADA, BOB), GameFixtures.questions().subList(0, 6), new Random(7), now))
                .satisfies(refusedAs("notEnoughQuestions"));
    }

    @Test
    void anAnswerBeforeTheRevealIsRefused() {
        Game game = game(null);
        step(game);
        assertThatThrownBy(() -> game.answer(ADA, 1, Choice.A, null, now.plusMillis(500))).satisfies(refusedAs("roundNotRevealed"));
    }

    @Test
    void anAnswerForAnotherRoundIsRefused() {
        Game game = game(null);
        reveal(game);
        assertThatThrownBy(() -> game.answer(ADA, 2, Choice.A, null, now.plusSeconds(1))).satisfies(refusedAs("roundMismatch"));
    }

    @Test
    void onlyItsPlayersPlayAGame() {
        Game game = game(null);
        reveal(game);
        PlayerIdentifier stranger = new PlayerIdentifier(UUID.randomUUID());
        assertThatThrownBy(() -> game.answer(stranger, 1, Choice.A, null, now)).satisfies(refusedAs("participantNotInGame"));
        assertThatThrownBy(() -> game.forfeit(stranger, now)).satisfies(refusedAs("participantNotInGame"));
    }

    /** Le temps du client, borné entre 250 ms et le temps du serveur ; sans lui, celui du serveur. */
    @ParameterizedTest
    @CsvSource(value = {"2000, 2000, 18", "3000, 2400, 18", "10, 250, 20", "-, 2400, 18"}, nullValues = "-")
    void theTimeOfTheClientIsBoundedByTheTimeOfTheServer(Long client, long retained, int points) {
        Game game = game(null);
        reveal(game);
        game.answer(ADA, 1, Choice.A, client, now.plusMillis(2400));
        assertThat(game.getRounds().getFirst().getAnswers().get(Seat.FIRST)).isEqualTo(new Answer(Choice.A, points, retained));
    }

    /** Le chrono de 10 s ne part qu'après les 860 ms d'apparition des réponses ; une réponse retardée par le réseau reste acceptée. */
    @ParameterizedTest
    @CsvSource({"10600, 10500", "11460, 9700"})
    void anAnswerDelayedByTheNetworkCountsWhenTheTimeOfTheClientFitsTheRound(long receivedAfter, long client) {
        Game game = game(null);
        reveal(game);
        game.answer(ADA, 1, Choice.A, client, now.plusMillis(receivedAfter));
        assertThat(game.getRounds().getFirst().getAnswers().get(Seat.FIRST).timeMs()).isEqualTo(client);
    }

    @Test
    void anAnswerInTheGraceButLongerThanTheRoundIsRefused() {
        Game game = game(null);
        reveal(game);
        assertThatThrownBy(() -> game.answer(ADA, 1, Choice.A, 11_160L, now.plusMillis(11_360))).satisfies(refusedAs("answerAfterDeadline"));
    }

    @Test
    void theRoundExpiresAfterTheGraceAndCountsAnEmptyAnswerForWhoeverDidNotAnswer() {
        Game game = game(null);
        reveal(game);
        Instant deadline = game.getRounds().getFirst().getAnswerDeadlineAt();
        game.answer(ADA, 1, Choice.A, 900L, now.plusSeconds(1));
        game.advance(deadline);
        assertThat(game.getRounds().getFirst().getStatus()).isEqualTo(RoundStatus.ANSWERABLE);
        game.advance(deadline.plusMillis(1000));
        assertThat(game.getRounds().getFirst().getStatus()).isEqualTo(RoundStatus.CLOSED);
        assertThat(game.getRounds().getFirst().getAnswers().get(Seat.SECOND)).isEqualTo(new Answer(null, 0, 10_860));
    }

    @Test
    void aFirstAnswerForAClosedRoundComesTooLate() {
        Game game = game(null);
        reveal(game);
        game.answer(ADA, 1, Choice.A, 900L, now.plusSeconds(1));
        step(game);
        assertThat(game.getCurrentRound()).isEqualTo(2);
        assertThatThrownBy(() -> game.answer(BOB, 1, Choice.A, 900L, now.plusSeconds(1))).satisfies(refusedAs("answerAfterDeadline"));
        while (game.getNextStepAt() != null) {
            step(game);
        }
        assertThatThrownBy(() -> game.answer(BOB, 7, Choice.A, 900L, now.plusSeconds(1))).satisfies(refusedAs("answerAfterDeadline"));
        game.answer(ADA, 1, Choice.A, 900L, now.plusSeconds(1));
    }

    @Test
    void theBestDuelScores160() {
        Game game = game(null);
        for (int round = 1; round <= 7; round++) {
            reveal(game);
            game.answer(ADA, round, Choice.A, 0L, now.plusMillis(500));
            game.answer(BOB, round, Choice.A, 0L, now.plusMillis(500));
        }
        assertThat(game.score(Seat.FIRST)).isEqualTo(160);
        assertThat(game.getWinner()).isNull();
    }

    @Test
    void cancellingAFinishedGameChangesNothing() {
        Game game = game(null);
        game.forfeit(ADA, now).cancel(CancelReason.ACCOUNT_DELETED, now.plusSeconds(1));
        assertThat(game.getStatus()).isEqualTo(GameStatus.FINISHED);
        assertThat(game.getCancelReason()).isNull();
        assertThat(game.getEndedAt()).isEqualTo(now);
    }

    @Test
    void theEndTellsWhatEachPlayerDid() {
        var questions = GameFixtures.illustratedQuestions();
        Game game = ready(new Game(GameFixtures.PLAYED, GameFixtures.opponents(ADA, BOB), questions, new Random(7), now));
        for (int round = 1; round <= 3; round++) {
            reveal(game);
            game.answer(ADA, round, Choice.A, 2999L, now.plusSeconds(4));
            game.answer(BOB, round, round == 1 ? Choice.A : Choice.B, 3000L, now.plusSeconds(4));
        }
        reveal(game);
        game.answer(ADA, 4, Choice.A, 2999L, now.plusSeconds(4));
        game.forfeit(BOB, now.plusSeconds(5));

        GameEnded ended = ended(game);
        assertThat(ended.winner()).isEqualTo(ADA);
        assertThat(ended.bot()).isNull();
        assertThat(ended.topic()).isEqualTo(GameFixtures.HISTORY);
        assertThat(ended.play().id()).isEqualTo(game.getId().id());
        assertThat(ended.endedAt()).isEqualTo(now.plusSeconds(5));
        assertThat(ended.first()).isEqualTo(new DuelTally(3 * 18 + 18, 4, 4, 2));
        assertThat(ended.second()).isEqualTo(new DuelTally(17, 1, 0, 1));
        assertThat(ended.answers()).containsExactly(
                new AnsweredQuestion(questions.get(0).getId(), 2, 2),
                new AnsweredQuestion(questions.get(1).getId(), 2, 1),
                new AnsweredQuestion(questions.get(2).getId(), 2, 1));
    }

    @Test
    void theBotIsNotCountedInWhatTheQuestionsTeach() {
        Game game = game(BotDifficulty.HARD);
        while (game.getNextStepAt() != null) {
            step(game);
        }
        assertThat(ended(game).bot()).isEqualTo(BotDifficulty.HARD);
        assertThat(ended(game).answers()).hasSize(7).allMatch(it -> it.answers() == 1 && it.correctAnswers() == 0);
    }

    @Test
    void aGameKeepsTheQuestionsItWasCreatedWith() {
        var questions = GameFixtures.questions();
        Game game = ready(new Game(GameFixtures.PLAYED, GameFixtures.opponents(ADA, BOB), questions, new Random(7), now));
        questions.getFirst().translate(Map.of(Language.EN, new Wording("Corrected", "a", "b", "c", "d", null))).estimate(Difficulty.HARD);
        assertThat(game.getRounds().getFirst().getWordings()).containsOnlyKeys(Language.FR);
        assertThat(game.getRounds().getFirst().getDifficulty()).isNull();
    }

    private static GameEnded ended(Game game) {
        Collection<Object> events = ReflectionTestUtils.invokeMethod(game, "domainEvents");
        return events.stream().filter(GameEnded.class::isInstance).map(GameEnded.class::cast).findFirst().orElseThrow();
    }

    private static Consumer<Throwable> refusedAs(String code) {
        return refusal -> assertThat(((Problem) refusal).getBody().getType()).hasToString("urn:joutio:game:" + code);
    }
}

