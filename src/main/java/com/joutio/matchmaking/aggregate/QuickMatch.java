package com.joutio.matchmaking.aggregate;

import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchAvailabilityChanged;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchCalled;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchClosed;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchJoined;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchOpened;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchTopicChanged;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.problem.QuickMatchProblem.OwnQuickMatch;
import com.joutio.matchmaking.problem.QuickMatchProblem.QuickMatchAlreadyJoined;
import com.joutio.matchmaking.problem.QuickMatchProblem.QuickMatchUnavailable;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.matchmaking.valueobject.QuickMatchRules;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/**
 * Une partie rapide : son joueur est partant, sur un sujet ou au hasard, pendant qu'il fait autre chose. Elle reste ouverte jusqu'à ce qu'un
 * autre joueur la rejoigne, qu'une recherche la rencontre, ou qu'il la ferme. Présent, il peut être choisi ; absent, il est appelé une fois,
 * et sans réponse elle se ferme. Deux parties rapides ne sont jamais appariées d'elles-mêmes.
 */
@Getter
public class QuickMatch extends AbstractAggregateRoot<QuickMatch> implements AggregateRoot<QuickMatch, QuickMatchIdentifier> {

    private final QuickMatchIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private @Nullable Association<Topic, TopicIdentifier> topic;
    /** Celui de son joueur la dernière fois qu'il était présent. */
    private int rating;
    private @Enumerated(EnumType.STRING) Availability availability = Availability.PRESENT;
    private final Instant createdAt;
    /** Appelé, et pas encore revenu. */
    private @Nullable Instant answerBefore;
    private @Nullable Instant endedAt;
    private @Nullable Association<Player, PlayerIdentifier> opponent;
    private @Nullable Association<Room, RoomIdentifier> room;
    private @Version Long version;

    /** Sans sujet, il est tiré avec l'adversaire. */
    public QuickMatch(PlayerIdentifier player, @Nullable TopicIdentifier topic, int rating, Instant now) {
        this.id = new QuickMatchIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.topic = topic == null ? null : Association.forId(topic);
        this.rating = rating;
        this.createdAt = now;
        registerEvent(new QuickMatchOpened(id, player));
    }

    /** Sur un autre sujet, ou au hasard sans sujet. */
    public QuickMatch changeTopic(@Nullable TopicIdentifier topic) {
        if (open() && !Objects.equals(this.topic == null ? null : this.topic.getId(), topic)) {
            this.topic = topic == null ? null : Association.forId(topic);
            registerEvent(new QuickMatchTopicChanged(id, player.getId()));
        }
        return this;
    }

    /** Revenu, il a répondu à l'appel. {@code rating} : le sien à cet instant, il a pu jouer entre-temps. */
    public QuickMatch become(Availability availability, int rating) {
        if (open() && this.availability != availability) {
            this.availability = availability;
            this.rating = rating;
            if (availability != Availability.AWAY) {
                answerBefore = null;
            }
            registerEvent(new QuickMatchAvailabilityChanged(id, player.getId(), availability));
        }
        return this;
    }

    /** Un adversaire attend, sur {@code topic} ou au hasard : son joueur absent est prévenu, une seule fois. */
    public QuickMatch call(PlayerIdentifier caller, @Nullable TopicIdentifier topic, Instant now) {
        if (open() && availability == Availability.AWAY && answerBefore == null) {
            answerBefore = QuickMatchRules.STANDARD.answerBefore(now);
            registerEvent(new QuickMatchCalled(id, player.getId(), caller, topic, now, answerBefore));
        }
        return this;
    }

    /** Un seul joueur la rejoint, et seulement quand le sien est présent. */
    public QuickMatch requireOpenTo(PlayerIdentifier other) {
        if (player.pointsTo(other)) {
            throw new OwnQuickMatch();
        }
        if (room != null) {
            throw new QuickMatchAlreadyJoined();
        }
        if (!open() || availability != Availability.PRESENT) {
            throw new QuickMatchUnavailable();
        }
        return this;
    }

    public boolean joinedBy(PlayerIdentifier other) {
        return opponent != null && opponent.pointsTo(other);
    }

    /** {@code topic} : celui du duel, tiré si elle était au hasard. */
    public QuickMatch join(PlayerIdentifier opponent, TopicIdentifier topic, RoomIdentifier room, Instant now) {
        this.opponent = Association.forId(opponent);
        this.topic = Association.forId(topic);
        this.room = Association.forId(room);
        this.endedAt = now;
        registerEvent(new QuickMatchJoined(id, player.getId(), room));
        return this;
    }

    public QuickMatch close(Instant now) {
        if (open()) {
            endedAt = now;
            registerEvent(new QuickMatchClosed(id, player.getId()));
        }
        return this;
    }

    public boolean open() {
        return endedAt == null;
    }
}
