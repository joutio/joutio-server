package com.joutio.progression.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.DuelGains;
import com.joutio.progression.configuration.ProgressionProperties;
import com.joutio.progression.repository.AllDuelGains;
import com.joutio.progression.valueobject.ActivityWindow;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.DuelGainsRules;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.progression.valueobject.PlayedDay;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class DuelGainsService {

    private final AllDuelGains gains;
    private final PlayerRatingService ratings;
    private final PlayerStatisticsService statistics;
    private final TopicMasteryService masteries;
    private final EarnedBadgeService badges;
    private final ProgressionProperties properties;
    private final Clock clock;

    /** Ce qu'un duel a rapporté à ses deux joueurs ; rien tant qu'il n'est pas compté. */
    @Transactional(readOnly = true)
    public List<DuelGains> of(GameIdentifier game) {
        return gains.findByGame(Association.forId(game));
    }

    /** Ce que ces parties ont rapporté au joueur ; une partie pas comptée est absente. */
    @Transactional(readOnly = true)
    public Map<GameIdentifier, DuelGains> of(PlayerIdentifier player, Collection<GameIdentifier> games) {
        return gains.findByPlayerAndGameIn(Association.forId(player), games.stream().map(Association::<Game, GameIdentifier>forId).toList())
                .stream().collect(Collectors.toMap(it -> it.getGame().getId(), Function.identity()));
    }

    /** « Aujourd'hui » est le jour du fuseau des jours joués. */
    @Transactional(readOnly = true)
    public ActivityWindow window(@Nullable LocalDate from, @Nullable LocalDate to) {
        return ActivityWindow.of(from, to, properties.dayOf(clock.instant()));
    }

    /** Les jours joués de la fenêtre ; un jour absent n'a pas été joué. */
    @Transactional(readOnly = true)
    public List<PlayedDay> playedDays(PlayerIdentifier player, ActivityWindow window) {
        return gains.findDays(Association.forId(player), window.from(), window.to());
    }

    @Transactional(readOnly = true)
    public int activeDays(PlayerIdentifier player) {
        return gains.countDays(Association.forId(player));
    }

    /** Les deux joueurs avancent ensemble, sur leur Elo d'avant le duel, et une seule fois par partie. */
    @ApplicationModuleListener
    void on(GameEnded event) {
        if (event.bot() != null || gains.existsByGame(Association.forId(event.game()))) {
            return;
        }
        PlayerIdentifier first = event.players().getFirst();
        PlayerIdentifier second = event.players().getLast();
        int firstRating = ratings.of(first).getRating();
        int secondRating = ratings.of(second).getRating();
        record(event, first, firstRating, event.first(), second, secondRating);
        record(event, second, secondRating, event.second(), first, firstRating);
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        gains.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    private void record(GameEnded event, PlayerIdentifier player, int rating, DuelTally tally, PlayerIdentifier opponent, int opponentRating) {
        DuelFact duel = new DuelFact(event.game(), event.topic(), opponent, outcome(event.winner(), player), tally,
                properties.dayOf(event.endedAt()), event.endedAt());
        Set<TitleTier> tiers = masteries.played(player, duel);
        boolean rated = DuelGainsRules.STANDARD.rated(gains.countByPlayerAndOpponentAndDayAndRatedTrue(Association.forId(player), Association.forId(opponent), duel.day()));
        int after = rated ? ratings.played(player, opponentRating, duel.outcome()).getRating() : rating;
        boolean opensDay = statistics.of(player).opensDay(duel.day());
        int dayStreak = statistics.played(player, duel).getDayStreak();
        Set<BadgeLevel> earned = badges.earn(player, duel);
        gains.save(new DuelGains(player, duel, after, after - rating, rated, opensDay ? dayStreak : null, earned, tiers));
    }

    private static DuelOutcome outcome(@Nullable PlayerIdentifier winner, PlayerIdentifier player) {
        if (winner == null) {
            return DuelOutcome.DRAW;
        }
        return winner.equals(player) ? DuelOutcome.WIN : DuelOutcome.LOSS;
    }
}
