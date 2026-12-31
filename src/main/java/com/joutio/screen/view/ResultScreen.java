package com.joutio.screen.view;

import com.joutio.game.aggregate.Game;
import com.joutio.game.entity.Round;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.game.valueobject.GameOutcome;
import com.joutio.game.valueobject.GameRules;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.game.valueobject.Seat;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.DuelGains;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.aggregate.TopicMastery;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.TitleTier;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * La fin d'un duel vue par l'un de ses joueurs. Un entraînement contre le bot ne rapporte rien ; un duel entre humains
 * n'a ni gains, ni Elo, ni maîtrise, ni séries tant que la progression ne l'a pas compté, et le signal
 * {@code GAME_GAINS} fait alors relire l'écran.
 *
 * @param opponent  l'adversaire, {@code null} si son compte est supprimé
 * @param opponentPresent l'adversaire regarde encore ce résultat
 * @param streakDay la série atteinte quand ce duel ouvre un jour joué du lecteur
 * @param rounds    les manches closes, dans l'ordre
 * @param chat      le fil commencé au salon ; rien contre le bot
 */
public record ResultScreen(GameIdentifier gameId, GameOutcome outcome, @Nullable PlayerIdentifier forfeiterId,
                           @Nullable CancelReason cancelReason, TopicItem topic, DuelPlayerCard me,
                           @Nullable DuelPlayerCard opponent, boolean opponentPresent, @Nullable BotDifficulty botDifficulty, int myScore,
                           int opponentScore, Tally tally, @Nullable Gains gains, @Nullable Elo elo,
                           @Nullable Mastery mastery, List<BadgeItem> badges, @Nullable Streaks streaks,
                           @Nullable Integer streakDay, List<ReviewRound> rounds, @Nullable ChatItem chat) {

    /** Le décompte des points du lecteur sur les manches closes. */
    public record Tally(int basePoints, int speedBonus, int correctAnswers, int fastAnswers, int answeredRounds,
                        int totalRounds) {}

    /** L'XP du duel ; {@code victoryBonus} en est la part due à la victoire. */
    public record Gains(int xp, int victoryBonus) {}

    /** L'Elo des deux joueurs après le duel. */
    public record Elo(int rating, int ratingChange, boolean rated, int peakRating, int ratedGames,
                      @Nullable Integer opponentRating, int opponentRatingChange, boolean opponentRated) {}

    public record Mastery(int xp, int xpGained, TitleTier tier, @Nullable TitleTier nextTier, int progressPercent,
                          int remainingXp, List<ReachedTitle> reachedTitles) {}

    /** Un palier atteint par ce duel ; sans titre saisi par le sujet, le client compose « palier · sujet ». */
    public record ReachedTitle(TitleTier tier, @Nullable String title) {}

    /** Les séries de jours joués en cours. */
    public record Streaks(int mine, int opponent) {}

    /**
     * Ce que la progression a compté d'un duel entre humains.
     *
     * @param opponentGains absents quand l'adversaire a supprimé son compte
     */
    public record Counted(DuelGains gains, @Nullable DuelGains opponentGains, PlayerRating rating,
                          TopicMastery mastery, Streaks streaks) {}

    public static ResultScreen of(Game game, PlayerIdentifier reader, boolean opponentPresent,
                                  Map<PlayerIdentifier, DuelPlayerCard> cards, Language language, @Nullable Counted counted, @Nullable ChatItem chat) {
        Seat me = game.seatOf(reader);
        PlayedTopic topic = game.playedTopic();
        PlayerIdentifier opponent = game.players().get(me.other().ordinal());
        List<Round> closed = game.getRounds().stream().filter(it -> it.getStatus() == RoundStatus.CLOSED).toList();
        Gains gains = null;
        Elo elo = null;
        Mastery mastery = null;
        List<BadgeItem> badges = List.of();
        Streaks streaks = null;
        Integer streakDay = null;
        if (counted != null) {
            gains = new Gains(counted.gains().getXp(), counted.gains().getVictoryBonus());
            elo = eloOf(counted, me.other() == Seat.FIRST ? game.getFirstRating() : game.getSecondRating());
            mastery = masteryOf(counted, topic, language);
            badges = counted.gains().getBadges().stream().sorted().map(BadgeItem::of).toList();
            streaks = counted.streaks();
            streakDay = counted.gains().getStreakDay();
        }
        return new ResultScreen(game.getId(), game.outcomeFor(reader),
                game.getForfeiter() == null ? null : game.getForfeiter().getId(), game.getCancelReason(),
                TopicItem.of(topic, language), cards.get(reader), cards.get(opponent),
                opponentPresent, game.getBot(), game.score(me),
                game.score(me.other()), tallyOf(closed, me), gains, elo, mastery, badges, streaks, streakDay,
                closed.stream().map(it -> ReviewRound.of(it, me, language)).toList(), chat);
    }

    private static Tally tallyOf(List<Round> closed, Seat me) {
        List<Round> correct = closed.stream().filter(it -> it.correct(me)).toList();
        int basePoints = correct.stream().mapToInt(Round::basePoints).sum();
        int speedBonus = correct.stream().mapToInt(it -> it.points(me) - it.basePoints()).sum();
        int fast = (int) correct.stream().filter(it -> it.fast(me)).count();
        int answered = (int) closed.stream().filter(it -> it.answered(me) && it.getAnswers().get(me).choice() != null).count();
        return new Tally(basePoints, speedBonus, correct.size(), fast, answered, GameRules.STANDARD.rounds());
    }

    /** Sans compte de l'adversaire, son Elo est celui du départ de la partie. */
    private static Elo eloOf(Counted counted, int opponentStartRating) {
        DuelGains mine = counted.gains();
        DuelGains theirs = counted.opponentGains();
        return new Elo(mine.getRating(), mine.getRatingChange(), mine.isRated(),
                Math.max(counted.rating().getPeakRating(), mine.getRating()), counted.rating().getRatedGames(),
                theirs == null ? opponentStartRating : theirs.getRating(),
                theirs == null ? 0 : theirs.getRatingChange(), theirs != null && theirs.isRated());
    }

    private static Mastery masteryOf(Counted counted, PlayedTopic topic, Language language) {
        MasteryItem mastery = MasteryItem.of(counted.mastery().getXp());
        List<ReachedTitle> reached = counted.gains().getTiers().stream().sorted()
                .map(tier -> new ReachedTitle(tier, topic.title(tier, language)))
                .toList();
        return new Mastery(mastery.xp(), counted.gains().getXp(), mastery.tier(), mastery.nextTier(),
                mastery.progressPercent(), mastery.remainingXp(), reached);
    }
}
