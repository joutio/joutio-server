package com.joutio.chat.web;

import com.joutio.chat.identifier.ChatMessageIdentifier;
import com.joutio.chat.problem.ChatProblem.MessageUnreadable;
import com.joutio.chat.service.ChatService;
import com.joutio.chat.valueobject.MessageContent;
import com.joutio.chat.valueobject.MessageContent.EmoteMessage;
import com.joutio.chat.valueobject.MessageContent.QuickReplyMessage;
import com.joutio.chat.valueobject.QuickReply;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Le fil se désigne par l'écran qui le montre : il n'existe pas avant son premier message. */
@RestController
@RequiredArgsConstructor
class ChatController {

    private final ChatService chats;

    @PostMapping("/api/rooms/{roomId}/chat/messages")
    @ResponseStatus(HttpStatus.CREATED)
    MessageCreated sendInRoom(@RequestAttribute PlayerIdentifier me, @PathVariable RoomIdentifier roomId, @RequestBody SendMessageRequest request) {
        return new MessageCreated(chats.send(roomId, me, request.content()));
    }

    @PostMapping("/api/games/{gameId}/chat/messages")
    @ResponseStatus(HttpStatus.CREATED)
    MessageCreated sendAfterGame(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId, @RequestBody SendMessageRequest request) {
        return new MessageCreated(chats.send(gameId, me, request.content()));
    }

    @PutMapping("/api/rooms/{roomId}/chat/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void readInRoom(@RequestAttribute PlayerIdentifier me, @PathVariable RoomIdentifier roomId) {
        chats.read(roomId, me);
    }

    @PutMapping("/api/games/{gameId}/chat/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void readAfterGame(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId) {
        chats.read(gameId, me);
    }

    /** L'un ou l'autre, jamais les deux. */
    record SendMessageRequest(@Nullable Cosmetic emote, @Nullable QuickReply quickReply) {

        MessageContent content() {
            if (emote != null && quickReply == null) {
                return new EmoteMessage(emote);
            }
            if (quickReply != null && emote == null) {
                return new QuickReplyMessage(quickReply);
            }
            throw new MessageUnreadable();
        }
    }

    record MessageCreated(ChatMessageIdentifier messageId) {}
}
