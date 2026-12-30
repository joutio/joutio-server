package com.joutio.notification.repository;

import com.joutio.notification.aggregate.PushDevice;
import com.joutio.notification.identifier.PushDeviceIdentifier;
import com.joutio.notification.valueobject.PushToken;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface PushDevices extends Repository<PushDevice, PushDeviceIdentifier> {

    PushDevice save(PushDevice device);

    void delete(PushDevice device);

    /** Une reprise libère l'installation et le jeton avant de les réécrire. */
    void flush();

    Optional<PushDevice> findById(PushDeviceIdentifier id);

    Optional<PushDevice> findByInstallationId(String installationId);

    List<PushDevice> findByInstallationIdOrToken(String installationId, PushToken token);

    List<PushDevice> findByPlayer(Association<Player, PlayerIdentifier> player);
}
