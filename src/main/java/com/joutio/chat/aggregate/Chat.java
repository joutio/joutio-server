package com.joutio.chat.aggregate;

import com.joutio.chat.entity.ChatMessage;
import com.joutio.chat.event.ChatEvent.ChatDeleted;
import com.joutio.chat.event.ChatEvent.ChatRead;
import com.joutio.chat.event.ChatEvent.MessageSent;
import com.joutio.chat.identifier.ChatIdentifier;
import com.joutio.chat.identifier.ChatMessageIdentifier;
import com.joutio.chat.problem.ChatProblem.ChatEnded;
import com.joutio.chat.problem.ChatProblem.NotInChat;
import com.joutio.chat.problem.ChatProblem.ReplyAwaited;
import com.joutio.chat.valueobject.ChatMoment;
import com.joutio.chat.valueobject.ChatRules;
import com.joutio.chat.valueobject.ChatStatus;
import com.joutio.chat.valueobject.MessageContent;
import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/**
 * Le fil de deux joueurs autour d'une partie. On n'y parle que trois fois de suite, et il se termine après sept jours de silence ;
 * il se lit toujours.
 */
@Getter
public class Chat extends AbstractAggregateRoot<Chat> implements AggregateRoot<Chat, ChatIdentifier> {

    private final ChatIdentifier id;
    /** Absent d'un fil commencé au résultat. */
    private final @Nullable Association<Room, RoomIdentifier> room;
    /** Absente tant que la partie n'est pas lancée. */
    private @Nullable Association<Game, GameIdentifier> game;
    private final Association<Player, PlayerIdentifier> first;
    private final Association<Player, PlayerIdentifier> second;
    private final Instant openedAt;
    private final @JoinColumn(name = "chat", nullable = false) @OrderBy("number") List<ChatMessage> messages = new ArrayList<>();
    /** Le dernier message que chacun a vu. */
    private int firstRead;
    private int secondRead;
    private @Version Long version;

    public Chat(@Nullable RoomIdentifier room, @Nullable GameIdentifier game, PlayerIdentifier first, PlayerIdentifier second, Instant openedAt) {
        this.id = new ChatIdentifier(UUID.randomUUID());
        this.room = room == null ? null : Association.forId(room);
        this.game = game == null ? null : Association.forId(game);
        this.first = Association.forId(first);
        this.second = Association.forId(second);
        this.openedAt = openedAt;
    }

    public ChatMessageIdentifier send(PlayerIdentifier author, MessageContent content, Instant now) {
        PlayerIdentifier recipient = opponentOf(author);
        switch (status(author, now)) {
            case ENDED -> throw new ChatEnded();
            case REPLY_AWAITED -> throw new ReplyAwaited();
            case OPEN -> {}
        }
        ChatMessage message = new ChatMessage(lastNumber() + 1, author, content, now);
        messages.add(message);
        registerEvent(new MessageSent(id, roomId(), gameId(), message.getId(), author, recipient, now));
        return message.getId();
    }

    /** Déjà tout lu : sans effet. */
    public Chat read(PlayerIdentifier player) {
        if (unread(player) > 0) {
            if (first.pointsTo(player)) {
                firstRead = lastNumber();
            } else {
                secondRead = lastNumber();
            }
            registerEvent(new ChatRead(id, roomId(), gameId(), player));
        }
        return this;
    }

    /** Le salon a mené à cette partie : le fil continue à son résultat. */
    public Chat continueAfter(GameIdentifier played) {
        game = Association.forId(played);
        return this;
    }

    public Chat delete() {
        registerEvent(new ChatDeleted(id, roomId(), gameId(), List.of(first.getId(), second.getId())));
        return this;
    }

    /** Son compte est supprimé : rien de lui ne reste. */
    public Chat eraseMessagesOf(PlayerIdentifier player) {
        messages.removeIf(message -> message.getAuthor().pointsTo(player));
        return this;
    }

    public ChatStatus status(PlayerIdentifier player, Instant now) {
        if (ChatRules.STANDARD.ended(messages.isEmpty() ? openedAt : messages.getLast().getSentAt(), now)) {
            return ChatStatus.ENDED;
        }
        return ChatRules.STANDARD.replyAwaited(inARow(player)) ? ChatStatus.REPLY_AWAITED : ChatStatus.OPEN;
    }

    /** Les messages de l'autre qu'il n'a pas vus. */
    public int unread(PlayerIdentifier player) {
        PlayerIdentifier opponent = opponentOf(player);
        int read = first.pointsTo(player) ? firstRead : secondRead;
        return (int) messages.stream().filter(message -> message.getNumber() > read && message.getAuthor().pointsTo(opponent)).count();
    }

    public ChatMoment moment() {
        return game == null ? ChatMoment.ROOM : ChatMoment.RESULT;
    }

    public Optional<ChatMessage> message(ChatMessageIdentifier message) {
        return messages.stream().filter(it -> it.getId().equals(message)).findFirst();
    }

    public boolean between(List<PlayerIdentifier> players) {
        return players.contains(first.getId()) && players.contains(second.getId());
    }

    public PlayerIdentifier opponentOf(PlayerIdentifier player) {
        if (first.pointsTo(player)) {
            return second.getId();
        }
        if (second.pointsTo(player)) {
            return first.getId();
        }
        throw new NotInChat();
    }

    private int inARow(PlayerIdentifier player) {
        return (int) messages.reversed().stream().takeWhile(message -> message.getAuthor().pointsTo(player)).count();
    }

    private int lastNumber() {
        return messages.isEmpty() ? 0 : messages.getLast().getNumber();
    }

    private @Nullable RoomIdentifier roomId() {
        return room == null ? null : room.getId();
    }

    private @Nullable GameIdentifier gameId() {
        return game == null ? null : game.getId();
    }
}
