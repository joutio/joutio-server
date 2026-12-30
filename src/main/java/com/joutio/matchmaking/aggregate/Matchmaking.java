package com.joutio.matchmaking.aggregate;

import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingCancelled;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingExpired;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingMatched;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingSearchStarted;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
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

/**
 * Un joueur cherche un adversaire sur un sujet, pendant dix secondes. La recherche est créée en préparation, puis démarrée
 * par son écran une fois affiché : avant cela, elle n'a ni échéance ni adversaire possible.
 */
@Getter
public class Matchmaking extends AbstractAggregateRoot<Matchmaking> implements AggregateRoot<Matchmaking, MatchmakingIdentifier> {

    private static final Duration SEARCH = Duration.ofSeconds(10);

    private final MatchmakingIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final Association<Topic, TopicIdentifier> topic;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, TopicName> topicNames;
    private final @ElementCollection Set<TopicTitle> topicTitles;
    private final @Enumerated(EnumType.STRING) TopicCategory topicCategory;
    private final @Nullable String topicBannerUrl;
    private final @Nullable String topicPictogramUrl;
    private final boolean topicOfficial;
    private final int rating;
    private @Enumerated(EnumType.STRING) MatchmakingStatus status = MatchmakingStatus.PREPARING;
    private final Instant createdAt;
    private @Nullable Instant deadlineAt;
    private @Nullable Instant endedAt;
    private @Nullable Association<Player, PlayerIdentifier> opponent;
    private @Nullable Association<Room, RoomIdentifier> room;
    private @Version Long version;

    public Matchmaking(PlayerIdentifier player, PlayedTopic played, int rating, Instant now) {
        this.id = new MatchmakingIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.topic = Association.forId(played.topicId());
        this.topicNames = new EnumMap<>(played.names());
        this.topicTitles = new HashSet<>(played.titles());
        this.topicCategory = played.category();
        this.topicBannerUrl = played.bannerUrl();
        this.topicPictogramUrl = played.pictogramUrl();
        this.topicOfficial = played.official();
        this.rating = rating;
        this.createdAt = now;
    }

    /** Déjà démarrée ou terminée : sans effet, les dix secondes ne repartent pas. */
    public Matchmaking start(Instant now) {
        if (status == MatchmakingStatus.PREPARING) {
            status = MatchmakingStatus.SEARCHING;
            deadlineAt = now.plus(SEARCH);
            registerEvent(new MatchmakingSearchStarted(id, player.getId(), now, deadlineAt));
        }
        return this;
    }

    /** Le sujet tel qu'il était au début de la recherche : ce que son écran en montre, même après sa suppression. */
    public PlayedTopic playedTopic() {
        return new PlayedTopic(topic.getId(), topicNames, topicCategory, topicBannerUrl, topicPictogramUrl, topicOfficial, topicTitles);
    }

    public Matchmaking match(PlayerIdentifier opponent, RoomIdentifier room, Instant now) {
        end(MatchmakingStatus.COMPLETED, now);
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
        return deadlineAt == null ? null : deadlineAt.minus(SEARCH);
    }

    /** Le début de la recherche, qui mesure l'attente ; une recherche jamais démarrée n'a que sa création. */
    private Instant startedAt() {
        var started = searchStartedAt();
        return started == null ? createdAt : started;
    }

    private void end(MatchmakingStatus status, Instant now) {
        this.status = status;
        this.endedAt = now;
    }
}
