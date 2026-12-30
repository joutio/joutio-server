package com.joutio.progression.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.LockerEvent.PlayerAvatarTakenOff;
import com.joutio.progression.event.LockerEvent.PlayerAvatarWorn;
import com.joutio.progression.event.LockerEvent.PlayerTitleTakenOff;
import com.joutio.progression.event.LockerEvent.PlayerTitleWorn;
import com.joutio.progression.identifier.LockerIdentifier;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Version;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/**
 * Ce que porte un joueur, avatar et titre. On ne choisit que ce qui est permis à cet instant ; ce qui est déjà porté le reste
 * quand le droit se perd.
 */
public class Locker extends AbstractAggregateRoot<Locker> implements AggregateRoot<Locker, LockerIdentifier> {

    private final @Getter LockerIdentifier id;
    private final @Getter Association<Player, PlayerIdentifier> player;
    private @Enumerated(EnumType.STRING) @Nullable AvatarStyle avatarStyle;
    private final @ElementCollection(fetch = FetchType.EAGER) @CollectionTable(name = "locker_traits", joinColumns = @JoinColumn(name = "locker")) @MapKeyColumn(name = "name") @Column(name = "value") Map<String, String> traits = new HashMap<>();
    private @Nullable Association<Topic, TopicIdentifier> titleTopic;
    private @Enumerated(EnumType.STRING) @Nullable TitleTier titleTier;
    private @Getter @Version Long version;

    public Locker(PlayerIdentifier player) {
        this.id = new LockerIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    public Optional<Avatar> avatar() {
        return Optional.ofNullable(avatarStyle).map(style -> new Avatar(style, traits));
    }

    public Optional<WornTitle> title() {
        return titleTopic == null ? Optional.empty() : Optional.of(new WornTitle(titleTopic.getId(), titleTier));
    }

    public Locker wearAvatar(Avatar next, boolean premium, Set<Article> owned) {
        if (avatar().equals(Optional.of(next))) {
            return this;
        }
        switch (next.style().state(premium, owned)) {
            case AVAILABLE -> {
            }
            case REWARD_LOCKED -> throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:authorization:articleLocked",
                    "This article is unlocked by a reward or Premium");
            case PREMIUM_LOCKED -> throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:authorization:premiumRequired",
                    "This feature is reserved for Premium accounts");
        }
        avatarStyle = next.style();
        traits.clear();
        traits.putAll(next.traits());
        registerEvent(new PlayerAvatarWorn(id, player.getId()));
        return this;
    }

    public Locker takeOffAvatar() {
        if (avatarStyle != null) {
            avatarStyle = null;
            traits.clear();
            registerEvent(new PlayerAvatarTakenOff(id, player.getId()));
        }
        return this;
    }

    /** {@code reached} : les paliers atteints dans le sujet du titre. */
    public Locker wearTitle(WornTitle next, Set<TitleTier> reached) {
        if (title().equals(Optional.of(next))) {
            return this;
        }
        if (!reached.contains(next.tier())) {
            String highest = reached.stream().max(Comparator.naturalOrder()).map(TitleTier::name).orElse("NONE");
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:titleNotEarned", "The title has not been unlocked",
                    Map.of("reachedGrade", highest));
        }
        titleTopic = Association.forId(next.topic());
        titleTier = next.tier();
        registerEvent(new PlayerTitleWorn(id, player.getId()));
        return this;
    }

    public Locker takeOffTitle() {
        if (titleTopic != null) {
            titleTopic = null;
            titleTier = null;
            registerEvent(new PlayerTitleTakenOff(id, player.getId()));
        }
        return this;
    }
}
