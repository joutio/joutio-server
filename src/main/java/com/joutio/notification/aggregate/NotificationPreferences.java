package com.joutio.notification.aggregate;

import com.joutio.notification.event.NotificationPreferencesEvent.NotificationCategoryDisabled;
import com.joutio.notification.event.NotificationPreferencesEvent.NotificationCategoryEnabled;
import com.joutio.notification.identifier.NotificationPreferencesIdentifier;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Version;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/** Les catégories qu'un joueur a coupées ; toutes les autres sont actives. {@code ACCOUNT} ne se coupe pas. */
@Getter
public class NotificationPreferences extends AbstractAggregateRoot<NotificationPreferences>
        implements AggregateRoot<NotificationPreferences, NotificationPreferencesIdentifier> {

    private final NotificationPreferencesIdentifier id;
    private final Association<Player, PlayerIdentifier> player;

    @ElementCollection
    @CollectionTable(name = "notification_preferences_disabled", joinColumns = @JoinColumn(name = "notification_preferences"))
    @Column(name = "category")
    @Enumerated(EnumType.STRING)
    private final Set<NotificationCategory> disabled = new HashSet<>();

    private @Version Long version;

    public NotificationPreferences(PlayerIdentifier player) {
        this.id = new NotificationPreferencesIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    public NotificationPreferences disable(NotificationCategory category) {
        if (category == NotificationCategory.ACCOUNT) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:notification:mandatoryCategory", "This notification category cannot be disabled");
        }
        if (disabled.add(category)) {
            registerEvent(new NotificationCategoryDisabled(id, player.getId(), category));
        }
        return this;
    }

    public NotificationPreferences enable(NotificationCategory category) {
        if (disabled.remove(category)) {
            registerEvent(new NotificationCategoryEnabled(id, player.getId(), category));
        }
        return this;
    }

    public boolean enabled(NotificationCategory category) {
        return !disabled.contains(category);
    }
}
