package com.joutio.chat.service;

import com.joutio.chat.aggregate.Chat;
import com.joutio.chat.identifier.ChatIdentifier;
import com.joutio.chat.identifier.ChatMessageIdentifier;
import com.joutio.chat.problem.ChatProblem.ChatUnavailable;
import com.joutio.chat.problem.ChatProblem.EmoteNotUsable;
import com.joutio.chat.repository.Chats;
import com.joutio.chat.valueobject.ChatStatus;
import com.joutio.chat.valueobject.MessageContent;
import com.joutio.chat.valueobject.MessageContent.EmoteMessage;
import com.joutio.collection.service.OwnedCosmeticService;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticType;
import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.problem.GameProblem.GameNotFound;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.event.RoomEvent.RoomCancelled;
import com.joutio.matchmaking.event.RoomEvent.RoomCompleted;
import com.joutio.matchmaking.event.RoomEvent.RoomExpired;
import com.joutio.matchmaking.event.RoomEvent.RoomFailed;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.problem.RoomProblem.RoomNotFound;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.problem.PlayerProblem.PlayerUnavailable;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.exception.ConcurrentChange;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class ChatService {

    private final Chats chats;
    private final RoomService rooms;
    private final GameService games;
    private final OwnedCosmeticService cosmetics;
    private final AccountService accounts;
    private final PlayerService players;
    private final BlockService blocks;
    private final Clock clock;

    public ChatMessageIdentifier send(RoomIdentifier room, PlayerIdentifier me, MessageContent content) {
        return send(of(seated(room, me)), me, content);
    }

    public ChatMessageIdentifier send(GameIdentifier game, PlayerIdentifier me, MessageContent content) {
        return send(of(played(game, me)), me, content);
    }

    public void read(RoomIdentifier room, PlayerIdentifier me) {
        read(of(seated(room, me)), me);
    }

    public void read(GameIdentifier game, PlayerIdentifier me) {
        read(of(played(game, me)), me);
    }

    @Transactional(readOnly = true)
    public Optional<Chat> find(ChatIdentifier id) {
        return chats.findById(id);
    }

    /**
     * Le fil des deux joueurs de ce salon, encore vide si personne n'a parlé. Aucun sans adversaire, contre le robot, après une
     * recherche, dont le salon n'est jamais montré, ni une fois la partie lancée. Un autre invité a son propre fil.
     */
    @Transactional(readOnly = true)
    public Optional<Chat> of(Room room) {
        List<PlayerIdentifier> seated = room.players();
        if (!room.waiting() || seated.size() < 2 || room.getOrigin() == RoomOrigin.MATCHMAKING) {
            return Optional.empty();
        }
        return Optional.of(chats.findByRoom(Association.forId(room.getId())).stream()
                .filter(chat -> chat.between(seated))
                .findFirst()
                .orElseGet(() -> new Chat(room.getId(), null, seated.getFirst(), seated.getLast(), clock.instant())));
    }

    /** Celui commencé au salon, sinon un fil encore vide. Aucun contre le robot, ni avant la fin de la partie. */
    @Transactional(readOnly = true)
    public Optional<Chat> of(Game game) {
        if (game.getStatus() != GameStatus.FINISHED || game.getBot() != null) {
            return Optional.empty();
        }
        return Optional.of(chats.findByGame(Association.forId(game.getId()))
                .orElseGet(() -> new Chat(null, game.getId(), game.getFirst().getId(), game.getSecond().getId(), game.getEndedAt())));
    }

    /** Un adversaire bloqué, suspendu ou parti termine le fil, sans que l'on dise pourquoi. */
    @Transactional(readOnly = true)
    public ChatStatus status(Chat chat, PlayerIdentifier me) {
        return reachable(me, chat.opponentOf(me)) ? chat.status(me, clock.instant()) : ChatStatus.ENDED;
    }

    @ApplicationModuleListener
    void on(RoomCompleted event) {
        chats.findByRoom(Association.forId(event.room())).forEach(chat -> {
            if (chat.between(event.players())) {
                chats.save(chat.continueAfter(event.game()));
            } else {
                chats.delete(chat.delete());
            }
        });
    }

    @ApplicationModuleListener
    void on(RoomCancelled event) {
        delete(event.room());
    }

    @ApplicationModuleListener
    void on(RoomExpired event) {
        delete(event.room());
    }

    @ApplicationModuleListener
    void on(RoomFailed event) {
        delete(event.room());
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        PlayerIdentifier player = new PlayerIdentifier(event.account().id());
        chats.findByPlayer(Association.forId(player)).forEach(chat -> chats.save(chat.eraseMessagesOf(player)));
    }

    private ChatMessageIdentifier send(Optional<Chat> open, PlayerIdentifier me, MessageContent content) {
        Chat chat = open.orElseThrow(ChatUnavailable::new);
        if (!reachable(me, chat.opponentOf(me))) {
            throw new PlayerUnavailable();
        }
        if (content instanceof EmoteMessage(Cosmetic emote) && !cosmetics.usable(me, CosmeticType.EMOTE).contains(emote)) {
            throw new EmoteNotUsable(emote);
        }
        ChatMessageIdentifier message = chat.send(me, content, clock.instant());
        chats.save(chat);
        return message;
    }

    /** Un fil encore vide n'a rien à lire : il ne s'enregistre pas. */
    private void read(Optional<Chat> open, PlayerIdentifier me) {
        open.filter(chat -> chat.unread(me) > 0).ifPresent(chat -> chats.save(chat.read(me)));
    }

    private void delete(RoomIdentifier room) {
        chats.findByRoom(Association.forId(room)).forEach(chat -> chats.delete(chat.delete()));
    }

    private Room seated(RoomIdentifier id, PlayerIdentifier me) {
        return rooms.find(id).filter(room -> room.players().contains(me)).orElseThrow(RoomNotFound::new);
    }

    private Game played(GameIdentifier id, PlayerIdentifier me) {
        return games.find(id).filter(game -> game.players().contains(me)).orElseThrow(GameNotFound::new);
    }

    private boolean reachable(PlayerIdentifier me, PlayerIdentifier opponent) {
        return players.find(opponent).isPresent() && !blocks.between(me, opponent)
                && accounts.suspension(new AccountIdentifier(opponent.id())).isEmpty();
    }
}
