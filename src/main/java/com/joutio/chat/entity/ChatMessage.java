package com.joutio.chat.entity;

import com.joutio.chat.aggregate.Chat;
import com.joutio.chat.identifier.ChatMessageIdentifier;
import com.joutio.chat.valueobject.MessageContent;
import com.joutio.chat.valueobject.MessageContent.EmoteMessage;
import com.joutio.chat.valueobject.MessageContent.QuickReplyMessage;
import com.joutio.chat.valueobject.QuickReply;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

/** Un message d'un fil, jamais modifié. Son contenu tient dans l'une des deux colonnes. */
@Getter
public class ChatMessage implements Entity<Chat, ChatMessageIdentifier> {

    private final ChatMessageIdentifier id;
    private final int number;
    private final Association<Player, PlayerIdentifier> author;
    private final @Nullable @Enumerated(EnumType.STRING) Cosmetic emote;
    private final @Nullable @Enumerated(EnumType.STRING) QuickReply quickReply;
    private final Instant sentAt;

    public ChatMessage(int number, PlayerIdentifier author, MessageContent content, Instant now) {
        this.id = new ChatMessageIdentifier(UUID.randomUUID());
        this.number = number;
        this.author = Association.forId(author);
        this.emote = content instanceof EmoteMessage message ? message.emote() : null;
        this.quickReply = content instanceof QuickReplyMessage message ? message.quickReply() : null;
        this.sentAt = now;
    }

    public MessageContent content() {
        return emote == null ? new QuickReplyMessage(quickReply) : new EmoteMessage(emote);
    }
}
