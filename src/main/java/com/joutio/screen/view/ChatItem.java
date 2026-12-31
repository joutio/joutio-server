package com.joutio.screen.view;

import com.joutio.chat.aggregate.Chat;
import com.joutio.chat.identifier.ChatMessageIdentifier;
import com.joutio.chat.valueobject.ChatStatus;
import com.joutio.chat.valueobject.QuickReply;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Le fil de deux joueurs vu par l'un d'eux, le même au salon et au résultat.
 *
 * @param unread       les messages de l'autre qu'il n'a pas vus
 * @param emotes       celles qu'il peut envoyer
 * @param quickReplies les phrases du moment
 */
public record ChatItem(ChatStatus status, int unread, List<Message> messages, List<Cosmetic> emotes, List<QuickReply> quickReplies) {

    /** Une emote ou une réponse rapide. */
    public record Message(ChatMessageIdentifier messageId, PlayerIdentifier authorId, @Nullable Cosmetic emote, @Nullable QuickReply quickReply,
                          Instant sentAt) {}

    public static ChatItem of(Chat chat, PlayerIdentifier reader, ChatStatus status, List<Cosmetic> emotes) {
        return new ChatItem(status, chat.unread(reader), chat.getMessages().stream()
                .map(it -> new Message(it.getId(), it.getAuthor().getId(), it.getEmote(), it.getQuickReply(), it.getSentAt()))
                .toList(), emotes, QuickReply.at(chat.moment()));
    }
}
