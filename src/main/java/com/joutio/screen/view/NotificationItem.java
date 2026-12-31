package com.joutio.screen.view;

import com.joutio.chat.valueobject.QuickReply;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.notification.valueobject.TopicUnpublishReason;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Une notification telle que la boîte et le toast la montrent : sans auteur ni sujet quand elle n'en a pas, ou plus. {@code roomId} : le salon d'un défi accepté ou d'un message, tant qu'il attend. {@code emote} ou {@code quickReply} : ce que dit un message. */
public record NotificationItem(NotificationIdentifier notificationId, NotificationType type, @Nullable PlayerCard actor,
                               @Nullable TopicItem topic, UUID sourceId, @Nullable GameIdentifier gameId,
                               @Nullable RoomIdentifier roomId,
                               @Nullable TopicUnpublishReason topicUnpublishReason, @Nullable Cosmetic emote, @Nullable QuickReply quickReply,
                               @Nullable Instant expiresAt, boolean read, Instant createdAt) {}
