package com.joutio.chat.repository;

import com.joutio.chat.aggregate.Chat;
import com.joutio.chat.identifier.ChatIdentifier;
import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Query;

public interface Chats extends Repository<Chat, ChatIdentifier> {

    Chat save(Chat chat);

    void delete(Chat chat);

    Optional<Chat> findById(ChatIdentifier id);

    List<Chat> findByRoom(Association<Room, RoomIdentifier> room);

    Optional<Chat> findByGame(Association<Game, GameIdentifier> game);

    @Query("select c from Chat c where c.first = :player or c.second = :player")
    List<Chat> findByPlayer(Association<Player, PlayerIdentifier> player);
}
