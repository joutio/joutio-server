package com.joutio.matchmaking.service;

import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.repository.Rooms;
import com.joutio.matchmaking.valueobject.RoomFailureReason;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.matchmaking.valueobject.RoomStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.event.BlockEvent.PlayerBlocked;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.PlayerService;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.service.VisitService;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class RoomService {

    private static final int FREE_ROOMS = 5;
    private static final int PREMIUM_ROOMS = 20;
    private static final int BOT_ROOMS = 5;
    private static final PlayerIdentifier BOT = new PlayerIdentifier(AccountIdentifier.SYSTEM.id());

    private final Rooms rooms;
    private final GamePreparationService preparation;
    private final TopicService topics;
    private final BlockService blocks;
    private final AccountService accounts;
    private final VisitService visits;
    private final Clock clock;

    /** Un salon partagé, rejoint par lien : un seul ouvert par sujet, dans la limite du plan. */
    public RoomIdentifier share(PlayerIdentifier initiator, TopicIdentifier topic) {
        requirePublished(topic);
        List<Room> open = opened(initiator, RoomOrigin.SHARED);
        if (open.stream().anyMatch(it -> it.getTopic().pointsTo(topic))) {
            throw new Problem(HttpStatus.CONFLICT, "urn:joutio:room:alreadyOpenOnTopic", "A room is already open for this player on this topic");
        }
        requireQuota(open.size(), accounts.premium(new AccountIdentifier(initiator.id())) ? PREMIUM_ROOMS : FREE_ROOMS, PREMIUM_ROOMS);
        return open(topic, RoomOrigin.SHARED, initiator, null, null);
    }

    public RoomIdentifier train(PlayerIdentifier initiator, TopicIdentifier topic, BotDifficulty difficulty) {
        requirePublished(topic);
        requireQuota(opened(initiator, RoomOrigin.BOT).size(), BOT_ROOMS, BOT_ROOMS);
        return open(topic, RoomOrigin.BOT, initiator, BOT, difficulty);
    }

    /** Le salon d'un défi accepté ou d'un appariement : déjà jugé. */
    RoomIdentifier open(TopicIdentifier topic, RoomOrigin origin, PlayerIdentifier initiator, @Nullable PlayerIdentifier second, @Nullable BotDifficulty bot) {
        PlayedTopic played = PlayedTopic.of(topics.find(topic).orElseThrow(RoomService::unavailable));
        return rooms.save(new Room(played, origin, initiator, second, bot, clock.instant())).getId();
    }

    /** Le second entré lance la partie, sauf si l'autre a fermé l'app sans qu'on ait pu le voir partir. */
    public void enter(RoomIdentifier id, PlayerIdentifier player) {
        change(id, room -> {
            if (!room.waiting() || room.present(player)) {
                return room.enter(player);
            }
            requirePublished(room.getTopic().getId());
            if (room.getOrigin() == RoomOrigin.SHARED && blocks.between(room.getInitiator().getId(), player)) {
                throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:player:unavailable", "This action is not available with this player");
            }
            room.enter(player);
            room.players().stream().filter(it -> !it.equals(player) && !visits.online(it)).forEach(room::leave);
            return room.ready() ? preparation.start(room)
                    .map(game -> room.complete(game, clock.instant()))
                    .orElseGet(() -> room.fail(RoomFailureReason.TOPIC_NOT_AVAILABLE_IN_LANGUAGE, clock.instant())) : room;
        });
    }

    public void leave(RoomIdentifier id, PlayerIdentifier player) {
        rooms.findById(id).ifPresent(room -> rooms.save(room.leave(player)));
    }

    public void remind(RoomIdentifier id, PlayerIdentifier player) {
        change(id, room -> room.remind(player, clock.instant()));
    }

    public void cancel(RoomIdentifier id, PlayerIdentifier player) {
        change(id, room -> room.cancel(player, clock.instant()));
    }

    @Transactional(readOnly = true)
    public Optional<Room> find(RoomIdentifier id) {
        return rooms.findById(id);
    }

    @Transactional(readOnly = true)
    public List<Room> waiting(PlayerIdentifier player) {
        return rooms.findByStatusAndPlayer(RoomStatus.WAITING_PLAYERS, Association.forId(player));
    }

    /** Ceux de ces joueurs qui attendent dans un salon. */
    @Transactional(readOnly = true)
    public Set<PlayerIdentifier> present(Collection<PlayerIdentifier> players) {
        return rooms.findByStatusAndPlayers(RoomStatus.WAITING_PLAYERS, players.stream().map(Association::<Player, PlayerIdentifier>forId).toList()).stream()
                .flatMap(room -> room.players().stream().filter(room::present))
                .filter(players::contains)
                .collect(Collectors.toSet());
    }

    @ApplicationModuleListener
    void on(PlayerWentOffline event) {
        if (!visits.online(event.player())) {
            waiting(event.player()).forEach(room -> rooms.save(room.leave(event.player())));
        }
    }

    @ApplicationModuleListener
    void on(PlayerBlocked event) {
        waiting(event.blocker()).stream().filter(it -> it.players().contains(event.blocked())).forEach(it -> rooms.save(it.cancel(clock.instant())));
    }

    @ApplicationModuleListener
    void on(AccountSuspended event) {
        waiting(new PlayerIdentifier(event.account().id())).forEach(it -> rooms.save(it.cancel(clock.instant())));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        waiting(new PlayerIdentifier(event.account().id())).forEach(it -> rooms.save(it.cancel(clock.instant())));
    }

    @ApplicationModuleListener
    void on(TopicDeleted event) {
        rooms.findByStatusAndTopic(RoomStatus.WAITING_PLAYERS, Association.forId(event.topic()))
                .forEach(it -> rooms.save(it.cancel(clock.instant())));
    }

    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        rooms.deleteEndedBefore(clock.instant().minus(Duration.ofMinutes(2)));
    }

    @Transactional(readOnly = true)
    List<RoomIdentifier> overdue() {
        return rooms.findByStatusAndExpiresAtBefore(RoomStatus.WAITING_PLAYERS, clock.instant()).stream().map(Room::getId).toList();
    }

    void expire(RoomIdentifier id) {
        rooms.findById(id).ifPresent(it -> rooms.save(it.expire(clock.instant())));
    }

    private List<Room> opened(PlayerIdentifier initiator, RoomOrigin origin) {
        return waiting(initiator).stream().filter(it -> it.getOrigin() == origin && it.getInitiator().pointsTo(initiator)).toList();
    }

    private void requirePublished(TopicIdentifier topic) {
        if (topics.find(topic).filter(Topic::published).isEmpty()) {
            throw unavailable();
        }
    }

    private static Problem unavailable() {
        return new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:unavailable", "This topic cannot be played");
    }

    private static void requireQuota(int open, int limit, int premiumLimit) {
        if (open >= limit) {
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:room:quotaExceeded", "The player has reached the maximum number of open rooms",
                    Map.of("limit", limit, "premiumLimit", premiumLimit));
        }
    }

    private void change(RoomIdentifier id, UnaryOperator<Room> change) {
        rooms.save(change.apply(rooms.findById(id).orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:room:notFound", "La salle " + id.id() + " n'existe pas"))));
    }
}
