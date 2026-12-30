package com.joutio.game.aggregate;

import com.joutio.game.entity.Round;
import com.joutio.game.event.GameEvent.GameCancelled;
import com.joutio.game.event.GameEvent.GameCreated;
import com.joutio.game.event.GameEvent.RoundAnnounced;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.event.GameEvent.GameForfeited;
import com.joutio.game.event.GameEvent.GameScheduled;
import com.joutio.game.event.GameEvent.QuestionAnswered;
import com.joutio.game.event.GameEvent.QuestionRevealed;
import com.joutio.game.event.GameEvent.RoundClosed;
import com.joutio.game.event.GameEvent.RoundStarted;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.topic.valueobject.Choice;
import com.joutio.game.valueobject.GameOutcome;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.SearchText;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicTitle;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.topic.valueobject.AnsweredQuestion;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.topic.aggregate.Question;
import com.joutio.game.valueobject.Seat;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/** Une partie garde ce qui a été joué : son sujet et ses questions tels qu'ils étaient à son début. Elle n'a qu'une horloge, {@code nextStepAt} : la prochaine chose à faire et son heure se lisent dans son état. */
@Getter
public class Game extends AbstractAggregateRoot<Game> implements AggregateRoot<Game, GameIdentifier> {

    /** Le temps laissé aux joueurs pour se dire prêts, chargement compris ; au-delà, la partie est annulée. */
    private static final Duration READINESS = Duration.ofSeconds(5);
    /** Entre le second « prêt » et la première annonce : la fin du face-à-face (1 s) se joue avant l'heure reçue. */
    private static final Duration KICKOFF = Duration.ofMillis(1400);
    /** Au-delà, la manche a été coupée par le serveur : elle est rejouée. */
    private static final Duration INTERRUPTED = Duration.ofSeconds(5);
    /** Au-delà, les joueurs sont partis : la partie est annulée, sans effet sur l'Elo ni l'XP. */
    private static final Duration ABANDONED = Duration.ofSeconds(90);

    private final GameIdentifier id;
    private final Association<Topic, TopicIdentifier> topic;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, TopicName> topicNames;
    private final String topicSearch;
    private final @ElementCollection Set<TopicTitle> topicTitles;
    private final @Enumerated(EnumType.STRING) TopicCategory topicCategory;
    private final @Nullable String topicBannerUrl;
    private final @Nullable String topicPictogramUrl;
    private final boolean topicOfficial;
    private final Association<Player, PlayerIdentifier> first;
    private final Association<Player, PlayerIdentifier> second;
    private final int firstRating;
    private final int secondRating;
    private final @Nullable @Enumerated(EnumType.STRING) BotDifficulty bot;
    private final @JoinColumn(name = "game_id", nullable = false) @OrderBy("number") List<Round> rounds;
    private final Instant createdAt;
    private @Enumerated(EnumType.STRING) GameStatus status = GameStatus.IN_PROGRESS;
    private int currentRound = 1;
    private boolean firstReady;
    private boolean secondReady;
    private @Nullable Instant nextStepAt;
    private @Nullable Instant endedAt;
    private int firstScore;
    private int secondScore;
    private @Nullable Association<Player, PlayerIdentifier> winner;
    private @Nullable Association<Player, PlayerIdentifier> forfeiter;
    private @Nullable @Enumerated(EnumType.STRING) CancelReason cancelReason;
    private @Version Long version;

    public Game(PlayedTopic played, Opponents opponents, List<Question> questions, RandomGenerator random, Instant now) {
        if (questions.size() != Round.LAST) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:game:notEnoughQuestions", questions.size() + " questions au lieu de " + Round.LAST);
        }
        this.id = new GameIdentifier(UUID.randomUUID());
        this.topic = Association.forId(played.topicId());
        this.topicNames = new EnumMap<>(played.names());
        this.topicSearch = played.names().values().stream().map(it -> SearchText.of(it.name())).collect(Collectors.joining(" "));
        this.topicTitles = new HashSet<>(played.titles());
        this.topicCategory = played.category();
        this.topicBannerUrl = played.bannerUrl();
        this.topicPictogramUrl = played.pictogramUrl();
        this.topicOfficial = played.official();
        this.first = Association.forId(opponents.first());
        this.second = Association.forId(opponents.second());
        this.firstRating = opponents.firstRating();
        this.secondRating = opponents.secondRating();
        this.bot = opponents.bot();
        this.rounds = new ArrayList<>(IntStream.rangeClosed(1, Round.LAST).mapToObj(number -> {
            Question sheet = questions.get(number - 1);
            return new Round(number, sheet, bot == null ? null : bot.draw(sheet.getCorrect(), random));
        }).toList());
        this.createdAt = now;
        this.secondReady = bot != null;
        this.nextStepAt = now.plus(READINESS);
        registerEvent(new GameCreated(id, players(), nextStepAt));
    }

    /**
     * L'écran du joueur peut jouer. Au dernier joueur prêt, la première manche prend son heure. Répétée, ou sur une partie
     * terminée ou annulée, sans effet.
     */
    public Game ready(PlayerIdentifier player, Instant now) {
        Seat seat = seatOf(player);
        if (status != GameStatus.IN_PROGRESS || ready(seat)) {
            return this;
        }
        if (seat == Seat.FIRST) {
            firstReady = true;
        } else {
            secondReady = true;
        }
        if (firstReady && secondReady) {
            nextStepAt = rounds.getFirst().schedule(now.plus(KICKOFF));
            registerEvent(new GameScheduled(id, players(), nextStepAt));
        }
        return this;
    }

    public boolean ready(Seat seat) {
        return seat == Seat.FIRST ? firstReady : secondReady;
    }

    public PlayedTopic playedTopic() {
        return new PlayedTopic(topic.getId(), topicNames, topicCategory, topicBannerUrl, topicPictogramUrl, topicOfficial, topicTitles);
    }

    /**
     * Une réponse déjà comptée est sans effet, même si la manche s'est fermée depuis : le client peut renvoyer sans risque.
     * Une première réponse à une manche close arrive trop tard.
     */
    public Game answer(PlayerIdentifier player, int number, Choice choice, @Nullable Long clientElapsedMs, Instant now) {
        Seat seat = seatOf(player);
        Round round = rounds.get(number - 1);
        if (round.missed(seat)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:game:answerAfterDeadline", "La réponse à la manche " + number + " est arrivée trop tard");
        }
        if (round.answered(seat)) {
            return this;
        }
        requireInProgress();
        if (number != currentRound) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:game:roundMismatch", "La manche en cours est la " + currentRound);
        }
        round.answer(seat, choice, clientElapsedMs, now);
        return answered(round, player, now);
    }

    public Game forfeit(PlayerIdentifier player, Instant now) {
        Seat seat = seatOf(player);
        if (forfeiter != null && forfeiter.pointsTo(player)) {
            return this;
        }
        requireInProgress();
        forfeiter = Association.forId(player);
        registerEvent(new GameForfeited(id, players(), player));
        return end(seat == Seat.FIRST ? second : first, now);
    }

    public Game cancel(CancelReason reason, Instant now) {
        if (status == GameStatus.IN_PROGRESS) {
            status = GameStatus.CANCELED;
            cancelReason = reason;
            endedAt = now;
            nextStepAt = null;
            registerEvent(new GameCancelled(id, players(), reason));
        }
        return this;
    }

    /** Fait ce qui est dû. Appelée trop tôt ou deux fois, elle ne change rien. */
    public Game advance(Instant now) {
        if (nextStepAt == null || now.isBefore(nextStepAt)) {
            return this;
        }
        Duration late = Duration.between(nextStepAt, now);
        if (late.compareTo(ABANDONED) > 0) {
            return cancel(CancelReason.GAME_STALLED, now);
        }
        Round round = rounds.get(currentRound - 1);
        return switch (round.getStatus()) {
            // Sans heure d'annonce, c'est le délai de préparation qui vient d'expirer.
            case CREATED -> round.getIntroAt() == null ? cancel(CancelReason.PLAYERS_NOT_READY, now) : announce(round, now);
            case ANNOUNCED -> start(round, now);
            case QUESTION_SHOWN -> reveal(round, now);
            case ANSWERABLE -> {
                if (late.compareTo(INTERRUPTED) > 0) {
                    yield start(round, now);
                }
                if (bot != null && !round.answered(Seat.SECOND)) {
                    round.answerOfBot();
                    yield answered(round, second.getId(), now);
                }
                yield close(round, now);
            }
            case CLOSED -> throw new IllegalStateException("Une manche close n'est jamais la manche en cours");
        };
    }

    private Game announce(Round round, Instant now) {
        nextStepAt = round.announce(now);
        registerEvent(new RoundAnnounced(id, players(), round.getNumber(), nextStepAt));
        return this;
    }

    private Game start(Round round, Instant now) {
        nextStepAt = round.start(now);
        registerEvent(new RoundStarted(id, players(), round.getNumber(), nextStepAt));
        return this;
    }

    private Game reveal(Round round, Instant now) {
        nextStepAt = round.reveal(now);
        registerEvent(new QuestionRevealed(id, players(), round.getNumber(), nextStepAt));
        return this;
    }

    private Game answered(Round round, PlayerIdentifier player, Instant now) {
        nextStepAt = round.nextStepAt();
        registerEvent(new QuestionAnswered(id, players(), round.getNumber(), player, nextStepAt));
        return round.complete() ? close(round, now) : this;
    }

    private Game close(Round round, Instant now) {
        round.close(now);
        if (round.getNumber() == Round.LAST) {
            registerEvent(new RoundClosed(id, players(), round.getNumber(), null));
            return end(leader(), now);
        }
        nextStepAt = rounds.get(currentRound).schedule(round.correctionEnd());
        registerEvent(new RoundClosed(id, players(), round.getNumber(), nextStepAt));
        currentRound++;
        return this;
    }

    private Game end(@Nullable Association<Player, PlayerIdentifier> winner, Instant now) {
        this.status = GameStatus.FINISHED;
        this.winner = winner;
        this.endedAt = now;
        this.nextStepAt = null;
        this.firstScore = score(Seat.FIRST);
        this.secondScore = score(Seat.SECOND);
        registerEvent(new GameEnded(id, topic.getId(), players(), bot, winner == null ? null : winner.getId(), tally(Seat.FIRST), tally(Seat.SECOND), learned(), now));
        return this;
    }

    private @Nullable Association<Player, PlayerIdentifier> leader() {
        int gap = score(Seat.FIRST) - score(Seat.SECOND);
        return gap == 0 ? null : gap > 0 ? first : second;
    }

    private DuelTally tally(Seat seat) {
        return new DuelTally(score(seat), count(it -> it.correct(seat)), count(it -> it.fast(seat)), count(it -> it.correct(seat) && it.getImageUrl() != null));
    }

    private int count(Predicate<Round> kept) {
        return (int) rounds.stream().filter(kept).count();
    }

    /** Ce que les manches closes apprennent de leurs questions ; le bot ne compte pas. */
    private List<AnsweredQuestion> learned() {
        List<Seat> humans = bot == null ? List.of(Seat.FIRST, Seat.SECOND) : List.of(Seat.FIRST);
        return rounds.stream()
                .filter(it -> it.getStatus() == RoundStatus.CLOSED)
                .map(it -> new AnsweredQuestion(it.getQuestion().getId(), humans.size(), (int) humans.stream().filter(it::correct).count()))
                .toList();
    }

    /** L'issue de la partie du côté de ce joueur. */
    public GameOutcome outcomeFor(PlayerIdentifier player) {
        return switch (status) {
            case IN_PROGRESS -> GameOutcome.IN_PROGRESS;
            case CANCELED -> GameOutcome.CANCELLED;
            case FINISHED -> {
                if (winner == null) {
                    yield GameOutcome.DRAW;
                }
                yield winner.pointsTo(player) ? GameOutcome.WIN : GameOutcome.LOSS;
            }
        };
    }

    public int score(Seat seat) {
        return rounds.stream().mapToInt(it -> it.points(seat)).sum();
    }

    public Seat seatOf(PlayerIdentifier player) {
        if (first.pointsTo(player)) {
            return Seat.FIRST;
        }
        if (second.pointsTo(player)) {
            return Seat.SECOND;
        }
        throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:game:participantNotInGame", "Ce joueur ne joue pas cette partie");
    }

    public List<PlayerIdentifier> players() {
        return List.of(first.getId(), second.getId());
    }

    private void requireInProgress() {
        if (status != GameStatus.IN_PROGRESS) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:game:notInProgress", "La partie est terminée");
        }
    }
}
