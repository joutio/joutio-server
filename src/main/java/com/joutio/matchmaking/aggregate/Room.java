package com.joutio.matchmaking.aggregate;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.matchmaking.event.RoomEvent.RoomCancelled;
import com.joutio.matchmaking.event.RoomEvent.RoomCompleted;
import com.joutio.matchmaking.event.RoomEvent.RoomCreated;
import com.joutio.matchmaking.event.RoomEvent.RoomEntered;
import com.joutio.matchmaking.event.RoomEvent.RoomExpired;
import com.joutio.matchmaking.event.RoomEvent.RoomFailed;
import com.joutio.matchmaking.event.RoomEvent.RoomLeft;
import com.joutio.matchmaking.event.RoomEvent.RoomReminded;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.RoomFailureReason;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.matchmaking.valueobject.RoomStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicTitle;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/** Le salon où deux joueurs s'attendent. La partie démarre dès qu'ils y sont tous les deux. */
@Getter
public class Room extends AbstractAggregateRoot<Room> implements AggregateRoot<Room, RoomIdentifier> {

    private static final Duration OPEN = Duration.ofDays(1);
    /** Deux joueurs appariés ont ce temps pour se retrouver : ils viennent d'être là tous les deux. */
    private static final Duration MATCHED_OPEN = Duration.ofSeconds(10);
    private static final Duration CALL_COOLDOWN = Duration.ofSeconds(10);

    private final RoomIdentifier id;
    private final Association<Topic, TopicIdentifier> topic;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, TopicName> topicNames;
    private final @ElementCollection Set<TopicTitle> topicTitles;
    private final @Enumerated(EnumType.STRING) TopicCategory topicCategory;
    private final @Nullable String topicBannerUrl;
    private final @Nullable String topicPictogramUrl;
    private final boolean topicOfficial;
    private final @Enumerated(EnumType.STRING) RoomOrigin origin;
    private final @Nullable @Enumerated(EnumType.STRING) BotDifficulty bot;
    private final Association<Player, PlayerIdentifier> initiator;
    /** Absent d'un salon partagé jusqu'à ce que quelqu'un y entre. */
    private @Nullable Association<Player, PlayerIdentifier> second;
    private boolean initiatorPresent;
    private boolean secondPresent;
    private @Nullable Instant initiatorCalledAt;
    private @Nullable Instant secondCalledAt;
    private @Enumerated(EnumType.STRING) RoomStatus status = RoomStatus.WAITING_PLAYERS;
    private final Instant createdAt;
    private final Instant expiresAt;
    private @Nullable Instant endedAt;
    private @Nullable Association<Game, GameIdentifier> game;
    private @Nullable @Enumerated(EnumType.STRING) RoomFailureReason failureReason;
    private @Version Long version;

    public Room(PlayedTopic played, RoomOrigin origin, PlayerIdentifier initiator, @Nullable PlayerIdentifier second, @Nullable BotDifficulty bot, Instant now) {
        this.id = new RoomIdentifier(UUID.randomUUID());
        this.topic = Association.forId(played.topicId());
        this.topicNames = new EnumMap<>(played.names());
        this.topicTitles = new HashSet<>(played.titles());
        this.topicCategory = played.category();
        this.topicBannerUrl = played.bannerUrl();
        this.topicPictogramUrl = played.pictogramUrl();
        this.topicOfficial = played.official();
        this.origin = origin;
        this.bot = bot;
        this.initiator = Association.forId(initiator);
        this.second = second == null ? null : Association.forId(second);
        this.secondPresent = bot != null;
        this.createdAt = now;
        this.expiresAt = now.plus(origin == RoomOrigin.MATCHMAKING ? MATCHED_OPEN : OPEN);
        registerEvent(new RoomCreated(id, players()));
    }

    /** Le sujet tel qu'il était à l'ouverture du salon : ce que son écran en montre, même après sa suppression. */
    public PlayedTopic playedTopic() {
        return new PlayedTopic(topic.getId(), topicNames, topicCategory, topicBannerUrl, topicPictogramUrl, topicOfficial, topicTitles);
    }

    /** Déjà présent, ou salon terminé : sans effet. Une partie lancée refuse encore un inconnu. */
    public Room enter(PlayerIdentifier player) {
        if (status == RoomStatus.COMPLETED) {
            requireSeat(player);
        }
        if (!waiting() || present(player)) {
            return this;
        }
        if (initiator.pointsTo(player)) {
            initiatorPresent = true;
        } else {
            if (second == null) {
                second = Association.forId(player);
            }
            requireSeat(player);
            secondPresent = true;
        }
        registerEvent(new RoomEntered(id, players(), player));
        return this;
    }

    /** Il garde sa place. Absent, étranger au salon ou salon terminé : sans effet. */
    public Room leave(PlayerIdentifier player) {
        if (waiting() && present(player)) {
            if (initiator.pointsTo(player)) {
                initiatorPresent = false;
            } else {
                secondPresent = false;
            }
            registerEvent(new RoomLeft(id, players(), player));
        }
        return this;
    }

    public Room remind(PlayerIdentifier caller, Instant now) {
        if (!waiting()) {
            return this;
        }
        if (!present(caller)) {
            throw refusal(HttpStatus.FORBIDDEN, "reminderNotAllowed", "Ce joueur ne peut pas relancer cette salle", Map.of("playerId", caller.id()));
        }
        boolean first = initiator.pointsTo(caller);
        Association<Player, PlayerIdentifier> called = first ? second : initiator;
        if (called == null || present(called.getId())) {
            throw refusal(HttpStatus.BAD_REQUEST, "reminderUnavailable", "Aucun adversaire absent à relancer", Map.of());
        }
        Instant remindableAt = remindableAt(caller);
        if (remindableAt != null && now.isBefore(remindableAt)) {
            throw refusal(HttpStatus.BAD_REQUEST, "reminderCooldown", "Prochaine relance possible à " + remindableAt, Map.of("remindableAt", remindableAt));
        }
        if (first) {
            initiatorCalledAt = now;
        } else {
            secondCalledAt = now;
        }
        registerEvent(new RoomReminded(id, players(), caller, called.getId(), topic.getId(), expiresAt, now));
        return this;
    }

    /** L'initiateur ; après un appariement, que personne n'a lancé, chacun des deux joueurs. */
    public Room cancel(PlayerIdentifier player, Instant now) {
        boolean allowed = origin == RoomOrigin.MATCHMAKING ? players().contains(player) : initiator.pointsTo(player);
        if (waiting() && !allowed) {
            throw refusal(HttpStatus.BAD_REQUEST, "playerNotInRoom", "Ce joueur ne peut pas annuler cette salle", Map.of("playerId", player.id()));
        }
        return cancel(now);
    }

    /** Un blocage, un compte supprimé ou un sujet supprimé ferme le salon. */
    public Room cancel(Instant now) {
        if (waiting()) {
            end(RoomStatus.CANCELLED, now);
            registerEvent(new RoomCancelled(id, players()));
        }
        return this;
    }

    public Room complete(GameIdentifier game, Instant now) {
        end(RoomStatus.COMPLETED, now);
        this.game = Association.forId(game);
        registerEvent(new RoomCompleted(id, players(), game, initiator.getId(), origin.challenge()));
        return this;
    }

    public Room fail(RoomFailureReason reason, Instant now) {
        end(RoomStatus.FAILED, now);
        this.failureReason = reason;
        registerEvent(new RoomFailed(id, players(), reason));
        return this;
    }

    /** Les deux joueurs arrivés, la partie se prépare : le salon n'expire plus. */
    public Room expire(Instant now) {
        if (waiting() && !ready() && !now.isBefore(expiresAt)) {
            end(RoomStatus.EXPIRED, now);
            registerEvent(new RoomExpired(id, players()));
        }
        return this;
    }

    public boolean ready() {
        return waiting() && initiatorPresent && secondPresent;
    }

    public boolean waiting() {
        return status == RoomStatus.WAITING_PLAYERS;
    }

    public boolean present(PlayerIdentifier player) {
        return initiator.pointsTo(player) ? initiatorPresent : second != null && second.pointsTo(player) && secondPresent;
    }

    /** Quand ce joueur pourra rappeler l'autre ; rien s'il ne l'a pas encore appelé. */
    public @Nullable Instant remindableAt(PlayerIdentifier caller) {
        Instant calledAt = initiator.pointsTo(caller) ? initiatorCalledAt : secondCalledAt;
        return calledAt == null ? null : calledAt.plus(CALL_COOLDOWN);
    }

    /** Les joueurs humains assis, l'initiateur d'abord. */
    public List<PlayerIdentifier> players() {
        return second == null || bot != null ? List.of(initiator.getId()) : List.of(initiator.getId(), second.getId());
    }

    private void requireSeat(PlayerIdentifier player) {
        if (!initiator.pointsTo(player) && (second == null || !second.pointsTo(player))) {
            throw origin == RoomOrigin.SHARED
                    ? refusal(HttpStatus.BAD_REQUEST, "alreadyFull", "Cette salle a déjà un second participant", Map.of("playerId", player.id()))
                    : refusal(HttpStatus.FORBIDDEN, "notInvited", "Ce joueur n'est pas l'invité de cette salle", Map.of("playerId", player.id()));
        }
    }

    private void end(RoomStatus status, Instant now) {
        this.status = status;
        this.endedAt = now;
    }

    private static Problem refusal(HttpStatus status, String code, String detail, Map<String, Object> context) {
        return new Problem(status, "urn:joutio:room:" + code, detail, context);
    }
}
