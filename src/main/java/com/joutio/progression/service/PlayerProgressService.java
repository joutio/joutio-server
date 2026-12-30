package com.joutio.progression.service;

import com.joutio.game.aggregate.Game;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.Map;
import java.util.Collection;
import java.util.EnumMap;
import com.joutio.game.identifier.GameIdentifier;
import java.util.List;
import java.time.LocalDate;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.aggregate.Player;
import com.joutio.player.event.FollowEvent.PlayerFollowed;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.DuelReward;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.configuration.ProgressionProperties;
import com.joutio.progression.event.RoomPlayed;
import com.joutio.progression.repository.DuelRewards;
import com.joutio.progression.repository.PlayerProgresses;
import com.joutio.progression.repository.TopicProgresses;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.DuelOutcome;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import com.joutio.progression.valueobject.ActivityWindow;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import com.joutio.progression.valueobject.BadgeStanding;
import com.joutio.progression.valueobject.PlayedDay;
import com.joutio.progression.valueobject.TopicTally;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class PlayerProgressService {

    private static final int RATED_DUELS_A_DAY = 2;

    private final PlayerProgresses progresses;
    private final TopicProgresses topics;
    private final DuelRewards rewards;
    private final ProgressionProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PlayerProgress of(PlayerIdentifier player) {
        return progress(player);
    }

    /** La série de jours encore vivante aujourd'hui, comptée dans le fuseau des jours joués. */
    @Transactional(readOnly = true)
    public int dayStreak(PlayerIdentifier player) {
        return progress(player).dayStreakOn(today());
    }

    /** « Aujourd'hui » est le jour du fuseau des jours joués. */
    @Transactional(readOnly = true)
    public ActivityWindow window(@Nullable LocalDate from, @Nullable LocalDate to) {
        return ActivityWindow.of(from, to, today());
    }

    /** Les jours joués de la fenêtre ; un jour absent n'a pas été joué. */
    @Transactional(readOnly = true)
    public List<PlayedDay> playedDays(PlayerIdentifier player, ActivityWindow window) {
        return rewards.findDays(Association.forId(player), window.from(), window.to());
    }

    @Transactional(readOnly = true)
    public int activeDays(PlayerIdentifier player) {
        return rewards.countDays(Association.forId(player));
    }

    /** Tout le catalogue, dans son ordre. La série d'assiduité montrée est celle en cours, même une fois le palier gagné. */
    @Transactional(readOnly = true)
    public List<BadgeStanding> badges(PlayerIdentifier player) {
        PlayerProgress played = progress(player);
        TopicTally tally = topics.tally(Association.forId(player));
        LocalDate today = today();
        return Arrays.stream(Badge.values()).map(badge -> {
            Map<BadgeTier, Instant> earned = earnedTiers(badge, played);
            return new BadgeStanding(badge, current(badge, earned, played, tally, today), earned);
        }).toList();
    }

    /** La date de chaque palier acquis. */
    private static Map<BadgeTier, Instant> earnedTiers(Badge badge, PlayerProgress played) {
        Map<BadgeTier, Instant> earned = new EnumMap<>(BadgeTier.class);
        badge.tiers().forEach(tier -> {
            Instant earnedAt = played.getBadges().get(new BadgeRung(badge, tier));
            if (earnedAt != null) {
                earned.put(tier, earnedAt);
            }
        });
        return earned;
    }

    /** Le compteur d'un exploit vaut 1 une fois acquis. */
    private static int current(Badge badge, Map<BadgeTier, Instant> earned, PlayerProgress played, TopicTally tally, LocalDate today) {
        if (badge.type() == BadgeType.FEAT) {
            return earned.size();
        }
        if (badge.metric() == BadgeMetric.DAILY_STREAK) {
            return played.dayStreakOn(today);
        }
        return played.value(badge.metric(), tally);
    }

    /** Ce qu'un duel a rapporté à ses deux joueurs ; rien tant qu'il n'est pas compté. */
    @Transactional(readOnly = true)
    public List<DuelReward> rewards(GameIdentifier game) {
        return rewards.findByGame(Association.forId(game));
    }

    /** Ce que ces parties ont rapporté au joueur ; une partie pas comptée est absente. */
    @Transactional(readOnly = true)
    public Map<GameIdentifier, DuelReward> rewards(PlayerIdentifier player, Collection<GameIdentifier> games) {
        return rewards.findByPlayerAndGameIn(Association.forId(player), games.stream().map(Association::<Game, GameIdentifier>forId).toList())
                .stream().collect(Collectors.toMap(reward -> reward.getGame().getId(), Function.identity()));
    }

    /** Les deux joueurs avancent ensemble, sur leur Elo d'avant le duel, et une seule fois par partie. */
    @ApplicationModuleListener
    void on(GameEnded event) {
        if (event.bot() != null || rewards.existsByGame(Association.forId(event.game()))) {
            return;
        }
        PlayerProgress first = progress(event.players().getFirst());
        PlayerProgress second = progress(event.players().getLast());
        int firstRating = first.getRating();
        int secondRating = second.getRating();
        record(event, first, second.getPlayer().getId(), secondRating, event.first());
        record(event, second, first.getPlayer().getId(), firstRating, event.second());
    }

    @ApplicationModuleListener
    void on(PlayerFollowed event) {
        progresses.save(progress(event.followed()).followedBy(event.follower(), topics.tally(Association.forId(event.followed())), clock.instant()));
    }

    @ApplicationModuleListener
    void on(RoomPlayed event) {
        if (event.challenge()) {
            progresses.save(progress(event.initiator()).challenged(event.game(), topics.tally(Association.forId(event.initiator())), clock.instant()));
        }
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        Association<Player, PlayerIdentifier> player = Association.forId(new PlayerIdentifier(event.account().id()));
        progresses.deleteByPlayer(player);
        topics.deleteByPlayer(player);
        rewards.deleteByPlayer(player);
    }

    private void record(GameEnded event, PlayerProgress progress, PlayerIdentifier opponent, int opponentRating, DuelTally tally) {
        Association<Player, PlayerIdentifier> player = progress.getPlayer();
        DuelFact duel = new DuelFact(event.game(), event.topic(), opponent, outcome(event.winner(), player.getId()), tally,
                event.endedAt().atZone(properties.zone()).toLocalDate(), event.endedAt());
        TopicProgress topic = topics.findForChangeByPlayerAndTopic(player, Association.forId(duel.topic())).orElseGet(() -> new TopicProgress(player.getId(), duel.topic()));
        var tiers = topic.gain(duel.xp(), duel.endedAt());
        topics.save(topic);
        boolean rated = rewards.countByPlayerAndOpponentAndDayAndRatedTrue(player, Association.forId(opponent), duel.day()) < RATED_DUELS_A_DAY;
        int change = rated ? progress.ratingChange(opponentRating, duel.outcome()) : 0;
        boolean opensDay = progress.opensDay(duel.day());
        var badges = progress.played(duel, rated, change, topics.tally(player));
        progresses.save(progress);
        rewards.save(new DuelReward(player.getId(), duel, progress.getRating(), change, rated, opensDay ? progress.getDayStreak() : null, badges, tiers));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(properties.zone()));
    }

    private PlayerProgress progress(PlayerIdentifier player) {
        return progresses.findByPlayer(Association.forId(player)).orElseGet(() -> new PlayerProgress(player));
    }

    private static DuelOutcome outcome(@Nullable PlayerIdentifier winner, PlayerIdentifier player) {
        if (winner == null) {
            return DuelOutcome.DRAW;
        }
        return winner.equals(player) ? DuelOutcome.WIN : DuelOutcome.LOSS;
    }
}
