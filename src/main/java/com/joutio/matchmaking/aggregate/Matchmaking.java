package com.joutio.matchmaking.aggregate;

import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingCancelled;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingExpired;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingMatched;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingSearchStarted;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.problem.MatchmakingProblem.MatchmakingEnded;
import com.joutio.matchmaking.problem.MatchmakingProblem.OpponentAlreadyFound;
import com.joutio.matchmaking.problem.MatchmakingProblem.OwnMatchmaking;
import com.joutio.matchmaking.valueobject.MatchmakingRules;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicTitle;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/**
 * Un joueur cherche un adversaire, pendant une minute, sur un sujet ou au hasard : le sujet est alors tiré avec l'adversaire. La recherche est créée en préparation, puis démarrée
 * par son écran une fois affiché : avant cela, elle n'a ni échéance ni adversaire possible.
 */
@Getter
public class Matchmaking extends AbstractAggregateRoot<Matchmaking> implements AggregateRoot<Matchmaking, MatchmakingIdentifier> {

    private final MatchmakingIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private @Nullable Association<Topic, TopicIdentifier> topic;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, TopicName> topicNames;
    private final @ElementCollection Set<TopicTitle> topicTitles;
    private @Nullable @Enumerated(EnumType.STRING) TopicCategory topicCategory;
    private @Nullable String topicBannerUrl;
    private @Nullable String topicPictogramUrl;
    private boolean topicOfficial;
    private final int rating;
    private @Enumerated(EnumType.STRING) MatchmakingStatus status = MatchmakingStatus.PREPARING;
    private final Instant createdAt;
    private @Nullable Instant deadlineAt;
    private @Nullable Instant endedAt;
    private @Nullable Association<Player, PlayerIdentifier> opponent;
    private @Nullable Association<Room, RoomIdentifier> room;
    private @Version Long version;

    /** Sans sujet, la recherche est au hasard. */
    public Matchmaking(PlayerIdentifier player, @Nullable PlayedTopic played, int rating, Instant now) {
        this.id = new MatchmakingIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.topicNames = new EnumMap<>(Language.class);
        this.topicTitles = new HashSet<>();
        this.rating = rating;
        this.createdAt = now;
        if (played != null) {
            on(played);
        }
    }

    /** Déjà démarrée ou terminée : sans effet, la minute ne repart pas. */
    public Matchmaking start(Instant now) {
        if (status == MatchmakingStatus.PREPARING) {
            status = MatchmakingStatus.SEARCHING;
            deadlineAt = MatchmakingRules.STANDARD.deadlineAt(now);
            registerEvent(new MatchmakingSearchStarted(id, player.getId(), now, deadlineAt));
        }
        return this;
    }

    /** Le sujet tel qu'il était au début de la recherche : ce que son écran en montre, même après sa suppression. Au hasard, rien avant l'adversaire. */
    public @Nullable PlayedTopic playedTopic() {
        return topic == null ? null : new PlayedTopic(topic.getId(), topicNames, topicCategory, topicBannerUrl, topicPictogramUrl, topicOfficial, topicTitles);
    }

    /** Un autre joueur choisit cette recherche : un seul l'obtient, et jamais après sa minute. */
    public Matchmaking requireOpenTo(PlayerIdentifier other, Instant now) {
        if (player.pointsTo(other)) {
            throw new OwnMatchmaking();
        }
        if (status == MatchmakingStatus.COMPLETED) {
            throw new OpponentAlreadyFound();
        }
        if (!searching(now)) {
            throw new MatchmakingEnded();
        }
        return this;
    }

    public boolean matchedWith(PlayerIdentifier other) {
        return opponent != null && opponent.pointsTo(other);
    }

    /** {@code played} : le sujet du duel ; il ne change que la recherche au hasard. */
    public Matchmaking match(PlayerIdentifier opponent, PlayedTopic played, RoomIdentifier room, Instant now) {
        end(MatchmakingStatus.COMPLETED, now);
        if (topic == null) {
            on(played);
        }
        this.opponent = Association.forId(opponent);
        this.room = Association.forId(room);
        registerEvent(new MatchmakingMatched(id, player.getId(), startedAt(), room));
        return this;
    }

    public Matchmaking cancel(Instant now) {
        if (status == MatchmakingStatus.PREPARING || status == MatchmakingStatus.SEARCHING) {
            end(MatchmakingStatus.CANCELLED, now);
            registerEvent(new MatchmakingCancelled(id, player.getId(), startedAt()));
        }
        return this;
    }

    public Matchmaking expire(Instant now) {
        if (status == MatchmakingStatus.SEARCHING && !searching(now)) {
            end(MatchmakingStatus.EXPIRED, now);
            registerEvent(new MatchmakingExpired(id, player.getId(), startedAt()));
        }
        return this;
    }

    public boolean searching(Instant now) {
        return status == MatchmakingStatus.SEARCHING && deadlineAt != null && now.isBefore(deadlineAt);
    }

    /** Quand la recherche a démarré ; {@code null} tant qu'elle est en préparation. */
    public @Nullable Instant searchStartedAt() {
        return deadlineAt == null ? null : MatchmakingRules.STANDARD.startedAt(deadlineAt);
    }

    /** Le début de la recherche, qui mesure l'attente ; une recherche jamais démarrée n'a que sa création. */
    private Instant startedAt() {
        var started = searchStartedAt();
        return started == null ? createdAt : started;
    }

    private void on(PlayedTopic played) {
        topic = Association.forId(played.topicId());
        topicNames.putAll(played.names());
        topicTitles.addAll(played.titles());
        topicCategory = played.category();
        topicBannerUrl = played.bannerUrl();
        topicPictogramUrl = played.pictogramUrl();
        topicOfficial = played.official();
    }

    private void end(MatchmakingStatus status, Instant now) {
        this.status = status;
        this.endedAt = now;
    }
}
