package com.joutio.notification.aggregate;

import com.joutio.notification.identifier.PushDeviceIdentifier;
import com.joutio.notification.valueobject.PushPlatform;
import com.joutio.notification.valueobject.PushToken;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un téléphone inscrit à l'envoi. Une installation, comme un jeton, n'appartient qu'à un joueur. */
@Getter
public class PushDevice extends AbstractAggregateRoot<PushDevice> implements AggregateRoot<PushDevice, PushDeviceIdentifier> {

    private final PushDeviceIdentifier id;
    private final String installationId;
    private final Association<Player, PlayerIdentifier> player;
    private PushToken token;
    private @Enumerated(EnumType.STRING) PushPlatform platform;
    private @Version Long version;

    public PushDevice(String installationId, PlayerIdentifier player, PushToken token, PushPlatform platform) {
        this.id = new PushDeviceIdentifier(UUID.randomUUID());
        this.installationId = installationId;
        this.player = Association.forId(player);
        this.token = token;
        this.platform = platform;
    }

    public PushDevice renew(PushToken token, PushPlatform platform) {
        this.token = token;
        this.platform = platform;
        return this;
    }
}
