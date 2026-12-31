package com.joutio.notification.repository;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.notification.aggregate.Notification;
import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface Notifications extends Repository<Notification, NotificationIdentifier> {

    Notification save(Notification notification);

    void delete(Notification notification);

    Optional<Notification> findById(NotificationIdentifier id);

    Page<Notification> findByRecipient(Association<Player, PlayerIdentifier> recipient, Pageable page);

    List<Notification> findByRecipient(Association<Player, PlayerIdentifier> recipient);

    List<Notification> findByRecipientAndReadAtIsNull(Association<Player, PlayerIdentifier> recipient);

    long countByRecipientAndReadAtIsNull(Association<Player, PlayerIdentifier> recipient);

    List<Notification> findByActor(Association<Player, PlayerIdentifier> actor);

    List<Notification> findByTypeAndSource(NotificationType type, UUID source);

    List<Notification> findByRoom(Association<Room, RoomIdentifier> room);

    List<Notification> findByTypeAndRecipientAndRoom(NotificationType type, Association<Player, PlayerIdentifier> recipient, Association<Room, RoomIdentifier> room);

    List<Notification> findByTypeAndRecipientAndGame(NotificationType type, Association<Player, PlayerIdentifier> recipient, Association<Game, GameIdentifier> game);

    List<Notification> findByExpiresAtLessThanEqual(Instant now);
}
