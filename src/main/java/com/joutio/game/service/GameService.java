package com.joutio.game.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.repository.Games;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.game.valueobject.HeadToHead;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.service.VisitService;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.Choice;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class GameService {

    private static final Duration REPLAYED_AFTER = Duration.ofMinutes(1);

    private final Games games;
    private final VisitService visits;
    private final Clock clock;

    public GameIdentifier create(PlayedTopic topic, Opponents opponents, List<Question> questions) {
        return games.save(new Game(topic, opponents, questions, ThreadLocalRandom.current(), clock.instant())).getId();
    }

    public void answer(GameIdentifier id, PlayerIdentifier player, int round, Choice choice, @Nullable Long clientElapsedMs) {
        change(id, game -> game.answer(player, round, choice, clientElapsedMs, clock.instant()));
    }

    public void ready(GameIdentifier id, PlayerIdentifier player) {
        change(id, game -> game.ready(player, clock.instant()));
    }

    public void forfeit(GameIdentifier id, PlayerIdentifier player) {
        change(id, game -> game.forfeit(player, clock.instant()));
    }

    public void cancel(GameIdentifier id, CancelReason reason) {
        change(id, game -> game.cancel(reason, clock.instant()));
    }

    void advance(GameIdentifier id) {
        change(id, game -> game.advance(clock.instant()));
    }

    @Transactional(readOnly = true)
    public Optional<Game> find(GameIdentifier id) {
        return games.findById(id);
    }

    /** Combien de parties se jouent, sur toutes les instances. */
    @Transactional(readOnly = true)
    public int running() {
        return games.countByStatus(GameStatus.IN_PROGRESS);
    }

    /** Ses parties en cours, les plus récentes d'abord. */
    @Transactional(readOnly = true)
    public List<Game> inProgress(PlayerIdentifier player) {
        return games.findByStatusAndPlayer(GameStatus.IN_PROGRESS, Association.forId(player));
    }

    /** Ceux de ces joueurs qui ont une partie en cours. */
    @Transactional(readOnly = true)
    public Set<PlayerIdentifier> playing(Collection<PlayerIdentifier> players) {
        List<Association<Player, PlayerIdentifier>> wanted = players.stream().map(Association::<Player, PlayerIdentifier>forId).toList();
        return games.findByStatusAndPlayers(GameStatus.IN_PROGRESS, wanted).stream()
                .flatMap(game -> game.players().stream())
                .filter(players::contains)
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public Page<Game> history(PlayerIdentifier player, GameHistoryFilter filter, Pageable page) {
        return games.findAll(filter.of(player), page);
    }

    /** Comme {@link #history}, les meilleurs scores du joueur d'abord. */
    @Transactional(readOnly = true)
    public Page<Game> bestScores(PlayerIdentifier player, GameHistoryFilter filter, Pageable page) {
        return games.findAll(filter.of(player).and(GameHistoryFilter.bestScoreFirst(player)), page);
    }

    /** Les joueurs déjà affrontés, hors entraînement. */
    @Transactional(readOnly = true)
    public Set<PlayerIdentifier> opponents(PlayerIdentifier player) {
        return Stream.concat(games.findSecondsAgainst(Association.forId(player)).stream(), games.findFirstsAgainst(Association.forId(player)).stream())
                .map(Association::getId)
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public HeadToHead between(PlayerIdentifier player, PlayerIdentifier opponent) {
        List<Game> played = games.findFinishedBetween(Association.forId(player), Association.forId(opponent));
        int wins = (int) played.stream().filter(it -> it.getWinner() != null && it.getWinner().pointsTo(player)).count();
        int draws = (int) played.stream().filter(it -> it.getWinner() == null).count();
        return new HeadToHead(played.size(), wins, played.size() - wins - draws, draws);
    }

    /** Ce qui a déjà été montré à ces joueurs sur ce sujet : le tirage suivant l'évite. */
    @Transactional(readOnly = true)
    public Set<QuestionIdentifier> shown(TopicIdentifier topic, Collection<PlayerIdentifier> players) {
        return games.findShownQuestions(Association.forId(topic), players.stream().map(Association::<Player, PlayerIdentifier>forId).toList())
                .stream().map(Association::getId).collect(Collectors.toSet());
    }

    /** Combien de questions différentes de ce sujet le joueur a répondues. */
    @Transactional(readOnly = true)
    public int answered(PlayerIdentifier player, TopicIdentifier topic) {
        return games.countAnsweredQuestions(Association.forId(player), Association.forId(topic));
    }

    @Transactional(readOnly = true)
    List<GameIdentifier> overdue() {
        return games.findByNextStepAtBefore(clock.instant().minusSeconds(1)).stream().map(Game::getId).toList();
    }

    /**
     * Contre un humain, quitter le jeu vaut abandon ; contre le bot, la partie se termine seule. Revenu entre-temps, le joueur
     * continue. Un départ relancé après {@code REPLAYED_AFTER} ne dit plus rien du joueur : il ne fait rien perdre.
     */
    @ApplicationModuleListener
    void on(PlayerWentOffline event) {
        if (event.at().isAfter(clock.instant().minus(REPLAYED_AFTER)) && !visits.online(event.player())) {
            inProgress(event.player())
                    .stream()
                    .filter(game -> game.getBot() == null)
                    .map(Game::getId)
                    .toList()
                    .forEach(game -> forfeit(game, event.player()));
        }
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        inProgress(new PlayerIdentifier(event.account().id())).forEach(game -> cancel(game.getId(), CancelReason.ACCOUNT_DELETED));
    }

    private void change(GameIdentifier id, UnaryOperator<Game> change) {
        games.save(change.apply(games.findForChangeById(id).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:game:notFound", "Cette partie n'existe pas"))));
    }
}
