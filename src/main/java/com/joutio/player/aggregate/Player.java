package com.joutio.player.aggregate;

import com.joutio.player.event.PlayerEvent.PlayerAutoTrainUpdated;
import com.joutio.player.event.PlayerEvent.PlayerBannerUpdated;
import com.joutio.player.event.PlayerEvent.PlayerBioUpdated;
import com.joutio.player.event.PlayerEvent.PlayerCountryUpdated;
import com.joutio.player.event.PlayerEvent.PlayerLanguageUpdated;
import com.joutio.player.event.PlayerEvent.PlayerPseudonymUpdated;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.valueobject.Banner;
import com.joutio.player.valueobject.Bio;
import com.joutio.player.valueobject.Country;
import com.joutio.player.valueobject.Pseudonym;
import com.joutio.shared.valueobject.Language;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.util.Objects;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un joueur : son profil public et ses réglages privés. Son identifiant est celui de son compte. */
@Getter
public class Player extends AbstractAggregateRoot<Player> implements AggregateRoot<Player, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private Pseudonym pseudonym;
    private @Nullable Bio bio;
    private @Nullable Country country;
    private @Nullable Banner banner;
    private @Enumerated(EnumType.STRING) Language language = Language.FR;
    private boolean autoTrainOnTimeout = true;
    private @Version Long version;

    public Player(PlayerIdentifier id, Pseudonym pseudonym) {
        this.id = id;
        this.pseudonym = pseudonym;
    }

    public Player updatePseudonym(Pseudonym next) {
        if (!next.equals(pseudonym)) {
            pseudonym = next;
            registerEvent(new PlayerPseudonymUpdated(id));
        }
        return this;
    }

    /** {@code null} l'efface, comme le pays et la bannière. */
    public Player updateBio(@Nullable Bio next) {
        if (!Objects.equals(next, bio)) {
            bio = next;
            registerEvent(new PlayerBioUpdated(id));
        }
        return this;
    }

    public Player updateCountry(@Nullable Country next) {
        if (!Objects.equals(next, country)) {
            country = next;
            registerEvent(new PlayerCountryUpdated(id));
        }
        return this;
    }

    public Player updateBanner(@Nullable Banner next) {
        if (!Objects.equals(next, banner)) {
            banner = next;
            registerEvent(new PlayerBannerUpdated(id));
        }
        return this;
    }

    public Player updateLanguage(Language next) {
        if (next != language) {
            language = next;
            registerEvent(new PlayerLanguageUpdated(id));
        }
        return this;
    }

    /** Jouer contre le bot quand aucun adversaire n'est trouvé. */
    public Player updateAutoTrain(boolean enabled) {
        if (enabled != autoTrainOnTimeout) {
            autoTrainOnTimeout = enabled;
            registerEvent(new PlayerAutoTrainUpdated(id));
        }
        return this;
    }
}
