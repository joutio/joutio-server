package com.joutio.notification.repository;

import com.joutio.notification.aggregate.PushMessage;
import com.joutio.notification.identifier.PushMessageIdentifier;
import com.joutio.notification.valueobject.PushStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Limit;

public interface PushMessages extends Repository<PushMessage, PushMessageIdentifier> {

    PushMessage save(PushMessage message);

    Optional<PushMessage> findById(PushMessageIdentifier id);

    List<PushMessage> findByStatusInAndDueAtLessThanEqualOrderByDueAt(Collection<PushStatus> statuses, Instant now, Limit limit);

    void deleteByRecipient(Association<Player, PlayerIdentifier> recipient);

    void deleteByCreatedAtBefore(Instant before);
}
