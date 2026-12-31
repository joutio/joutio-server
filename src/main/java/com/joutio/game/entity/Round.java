package com.joutio.game.entity;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.RoundIdentifier;
import com.joutio.game.problem.GameProblem.AnswerAfterDeadline;
import com.joutio.game.problem.GameProblem.RoundNotRevealed;
import com.joutio.game.valueobject.Answer;
import com.joutio.game.valueobject.BotAnswer;
import org.hibernate.annotations.BatchSize;
import com.joutio.game.valueobject.GameRules;
import com.joutio.game.valueobject.RoundRules;
import com.joutio.topic.valueobject.Choice;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.game.valueobject.Seat;
import com.joutio.topic.valueobject.Wording;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.Difficulty;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

/** Une manche : la question figée au début de la partie, son chrono et la réponse de chaque joueur. */
@Getter
public class Round implements Entity<Game, RoundIdentifier> {

    private final RoundIdentifier id;
    private final int number;
    private final Association<Question, QuestionIdentifier> question;
    private final @Enumerated(EnumType.STRING) Choice correct;
    private final @Nullable String imageUrl;
    private final @Nullable @Enumerated(EnumType.STRING) Difficulty difficulty;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, Wording> wordings;
    /** Un score se lit des réponses : une page de 50 parties charge ses 350 manches en une fois. */
    private final @ElementCollection @BatchSize(size = 350) @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "seat") Map<Seat, Answer> answers = new EnumMap<>(Seat.class);
    private final @Nullable BotAnswer bot;
    private @Enumerated(EnumType.STRING) RoundStatus status = RoundStatus.CREATED;
    private @Nullable Instant introAt;
    private @Nullable Instant shownAt;
    private @Nullable Instant revealAt;
    private @Nullable Instant revealedAt;
    private @Nullable Instant answerDeadlineAt;
    private @Nullable Instant closedAt;

    public Round(int number, Question sheet, @Nullable BotAnswer bot) {
        this.id = new RoundIdentifier(UUID.randomUUID());
        this.number = number;
        this.question = Association.forId(sheet.getId());
        this.correct = sheet.getCorrect();
        this.imageUrl = sheet.getImageUrl();
        this.difficulty = sheet.getDifficulty();
        this.wordings = Map.copyOf(sheet.getWordings());
        this.bot = bot;
    }

    /** Fixe l'heure de l'annonce, et donc celle de la question, pour que les écrans les préparent. */
    public Instant schedule(Instant at) {
        introAt = at;
        shownAt = RoundRules.STANDARD.shownAt(at);
        return introAt;
    }

    /** La manche s'annonce ; rend l'heure de sa question. */
    public Instant announce(Instant now) {
        schedule(now);
        status = RoundStatus.ANNOUNCED;
        return shownAt;
    }

    public Instant start(Instant now) {
        status = RoundStatus.QUESTION_SHOWN;
        shownAt = now;
        revealAt = RoundRules.STANDARD.revealAt(now);
        return revealAt;
    }

    public Instant reveal(Instant now) {
        status = RoundStatus.ANSWERABLE;
        revealedAt = now;
        answerDeadlineAt = RoundRules.STANDARD.answerDeadlineAt(now);
        return nextStepAt();
    }

    /** La réponse du bot si elle est attendue, sinon la fin du temps de réponse, grâce comprise. */
    public Instant nextStepAt() {
        return bot != null && !answered(Seat.SECOND)
                ? revealedAt.plusMillis(bot.thinkingMs())
                : RoundRules.STANDARD.closesAt(answerDeadlineAt);
    }

    public void answer(Seat seat, Choice choice, @Nullable Long clientElapsedMs, Instant receivedAt) {
        if (status != RoundStatus.ANSWERABLE) {
            throw new RoundNotRevealed(number);
        }
        long elapsedMs = RoundRules.STANDARD.elapsedMs(clientElapsedMs, Duration.between(revealedAt, receivedAt).toMillis());
        if (receivedAt.isAfter(RoundRules.STANDARD.closesAt(answerDeadlineAt)) || RoundRules.STANDARD.tooLong(elapsedMs)) {
            throw new AnswerAfterDeadline(number);
        }
        answers.put(seat, new Answer(choice, points(choice, elapsedMs), elapsedMs));
    }

    public void answerOfBot() {
        answers.put(Seat.SECOND, new Answer(bot.botChoice(), points(bot.botChoice(), bot.thinkingMs()), bot.thinkingMs()));
    }

    /** Clôt la manche ; un joueur qui n'a pas répondu marque zéro. */
    public void close(Instant now) {
        for (Seat seat : Seat.values()) {
            answers.putIfAbsent(seat, new Answer(null, 0, RoundRules.STANDARD.answering().toMillis()));
        }
        status = RoundStatus.CLOSED;
        closedAt = now;
    }

    /** L'heure à laquelle la manche suivante s'annonce, une fois la correction montrée. */
    public Instant correctionEnd() {
        return RoundRules.STANDARD.nextIntroAt(closedAt);
    }

    /** Ce que vaut une bonne réponse, hors vitesse : dix points, le double à la dernière manche. */
    public int basePoints() {
        return RoundRules.STANDARD.basePoints(bonus());
    }

    public boolean answered(Seat seat) {
        return answers.containsKey(seat);
    }

    /** La manche s'est close sans réponse de ce joueur : la réponse vide qui lui est comptée n'est pas la sienne. */
    public boolean missed(Seat seat) {
        return answered(seat) && answers.get(seat).choice() == null;
    }

    public boolean complete() {
        return answers.size() == Seat.values().length;
    }

    /** La question a paru : avant cela, personne ne la connaît. */
    public boolean shown() {
        return status != RoundStatus.CREATED && status != RoundStatus.ANNOUNCED;
    }

    public boolean bonus() {
        return GameRules.STANDARD.last(number);
    }

    public int points(Seat seat) {
        return answered(seat) ? answers.get(seat).points() : 0;
    }

    public boolean correct(Seat seat) {
        return answered(seat) && answers.get(seat).choice() == correct;
    }

    public boolean fast(Seat seat) {
        return correct(seat) && RoundRules.STANDARD.fast(answers.get(seat).timeMs());
    }

    private int points(Choice choice, long elapsedMs) {
        return choice == correct ? RoundRules.STANDARD.points(bonus(), elapsedMs) : 0;
    }
}
