package com.joutio.matchmaking.repository;

import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.RoomStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Rooms extends Repository<Room, RoomIdentifier> {

    Room save(Room room);

    Optional<Room> findById(RoomIdentifier id);

    @Query("select r from Room r where r.status = :status and (r.initiator = :player or r.second = :player)")
    List<Room> findByStatusAndPlayer(RoomStatus status, Association<Player, PlayerIdentifier> player);

    @Query("select r from Room r where r.status = :status and (r.initiator in :players or r.second in :players)")
    List<Room> findByStatusAndPlayers(RoomStatus status, Collection<Association<Player, PlayerIdentifier>> players);

    List<Room> findByStatusAndTopic(RoomStatus status, Association<Topic, TopicIdentifier> topic);

    List<Room> findByStatusAndExpiresAtBefore(RoomStatus status, Instant limit);

    List<Room> findByStatusAndStartsAtLessThanEqual(RoomStatus status, Instant now);

    @Modifying
    @Query("delete from Room r where r.endedAt < :limit")
    void deleteEndedBefore(Instant limit);
}
