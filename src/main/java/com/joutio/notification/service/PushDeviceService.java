package com.joutio.notification.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.notification.aggregate.PushDevice;
import com.joutio.notification.identifier.PushDeviceIdentifier;
import com.joutio.notification.repository.PushDevices;
import com.joutio.notification.valueobject.PushPlatform;
import com.joutio.notification.valueobject.PushToken;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** Les téléphones inscrits à l'envoi. */
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class PushDeviceService {

    private final PushDevices devices;

    /** L'installation ou le jeton repris est retiré à son titulaire précédent. */
    public void register(PlayerIdentifier me, String installationId, PushToken token, PushPlatform platform) {
        Optional<PushDevice> mine = Optional.empty();
        for (PushDevice holder : devices.findByInstallationIdOrToken(installationId, token)) {
            if (holder.getInstallationId().equals(installationId) && holder.getPlayer().pointsTo(me)) {
                mine = Optional.of(holder);
            } else {
                devices.delete(holder);
            }
        }
        devices.flush();
        devices.save(mine.map(it -> it.renew(token, platform)).orElseGet(() -> new PushDevice(installationId, me, token, platform)));
    }

    /** Sans effet si l'installation n'est pas la sienne. */
    public void unregister(PlayerIdentifier me, String installationId) {
        devices.findByInstallationId(installationId).filter(it -> it.getPlayer().pointsTo(me)).ifPresent(devices::delete);
    }

    @Transactional(readOnly = true)
    public List<PushDevice> of(PlayerIdentifier player) {
        return devices.findByPlayer(Association.forId(player));
    }

    @Transactional(readOnly = true)
    Optional<PushDevice> find(PushDeviceIdentifier id) {
        return devices.findById(id);
    }

    /** Expo ne connaît plus ce jeton. */
    void forget(PushDeviceIdentifier id, PushToken token) {
        devices.findById(id).filter(it -> it.getToken().equals(token)).ifPresent(devices::delete);
    }

    @ApplicationModuleListener
    void on(AccountSuspended event) {
        removeAll(new PlayerIdentifier(event.account().id()));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        removeAll(new PlayerIdentifier(event.account().id()));
    }

    private void removeAll(PlayerIdentifier player) {
        of(player).forEach(devices::delete);
    }
}
