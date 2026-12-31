package com.joutio.collection.aggregate;

import com.joutio.collection.event.LoadoutEvent.PlayerAvatarTakenOff;
import com.joutio.collection.event.LoadoutEvent.PlayerAvatarWorn;
import com.joutio.collection.event.LoadoutEvent.PlayerTitleTakenOff;
import com.joutio.collection.event.LoadoutEvent.PlayerTitleWorn;
import com.joutio.collection.identifier.LoadoutIdentifier;
import com.joutio.collection.problem.LoadoutProblem.CosmeticLocked;
import com.joutio.collection.problem.LoadoutProblem.TitleNotEarned;
import com.joutio.collection.valueobject.Avatar;
import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticState;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.identity.problem.AccountProblem.PremiumRequired;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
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

/**
 * Ce que porte un joueur, avatar et titre. On ne choisit que ce qui est permis à cet instant ; un avatar que Premium
 * prêtait est rendu avec lui.
 */
public class Loadout extends AbstractAggregateRoot<Loadout> implements AggregateRoot<Loadout, LoadoutIdentifier> {

    private final @Getter LoadoutIdentifier id;
    private final @Getter Association<Player, PlayerIdentifier> player;
    private @Enumerated(EnumType.STRING) @Nullable AvatarStyle avatarStyle;
    private final @ElementCollection(fetch = FetchType.EAGER) @MapKeyColumn(name = "name") @Column(name = "value") Map<String, String> traits = new HashMap<>();
    private @Nullable Association<Topic, TopicIdentifier> titleTopic;
    private @Enumerated(EnumType.STRING) @Nullable TitleTier titleTier;
    private @Getter @Version Long version;

    public Loadout(PlayerIdentifier player) {
        this.id = new LoadoutIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    public Optional<Avatar> avatar() {
        return Optional.ofNullable(avatarStyle).map(style -> new Avatar(style, traits));
    }

    public Optional<WornTitle> title() {
        return titleTopic == null ? Optional.empty() : Optional.of(new WornTitle(titleTopic.getId(), titleTier));
    }

    public Loadout wearAvatar(Avatar next, boolean premium, Set<Cosmetic> owned) {
        if (avatar().equals(Optional.of(next))) {
            return this;
        }
        for (Cosmetic cosmetic : next.cosmetics()) {
            switch (cosmetic.state(premium, owned)) {
                case AVAILABLE -> {
                }
                case REWARD_LOCKED -> throw new CosmeticLocked();
                case PREMIUM_LOCKED -> throw new PremiumRequired("This feature is reserved for Premium accounts");
            }
        }
        avatarStyle = next.style();
        traits.clear();
        traits.putAll(next.traits());
        registerEvent(new PlayerAvatarWorn(id, player.getId()));
        return this;
    }

    public Loadout takeOffAvatar() {
        if (avatarStyle != null) {
            avatarStyle = null;
            traits.clear();
            registerEvent(new PlayerAvatarTakenOff(id, player.getId()));
        }
        return this;
    }

    /** Rend l'avatar dont le style n'est plus permis ; un style gagné reste porté. */
    public Loadout returnLentAvatar(boolean premium, Set<Cosmetic> owned) {
        if (avatarStyle == null || avatarStyle.state(premium, owned) == CosmeticState.AVAILABLE) {
            return this;
        }
        return takeOffAvatar();
    }

    /** {@code reached} : les paliers atteints dans le sujet du titre. */
    public Loadout wearTitle(WornTitle next, Set<TitleTier> reached) {
        if (title().equals(Optional.of(next))) {
            return this;
        }
        if (!reached.contains(next.tier())) {
            String highest = reached.stream().max(Comparator.naturalOrder()).map(TitleTier::name).orElse("NONE");
            throw new TitleNotEarned(highest);
        }
        titleTopic = Association.forId(next.topic());
        titleTier = next.tier();
        registerEvent(new PlayerTitleWorn(id, player.getId()));
        return this;
    }

    public Loadout takeOffTitle() {
        if (titleTopic != null) {
            titleTopic = null;
            titleTier = null;
            registerEvent(new PlayerTitleTakenOff(id, player.getId()));
        }
        return this;
    }
}
