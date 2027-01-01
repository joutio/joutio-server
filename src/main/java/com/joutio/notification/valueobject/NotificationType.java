package com.joutio.notification.valueobject;

/** Ce qu'annonce une notification ; sa catégorie de préférence en découle. */
public enum NotificationType {
    FOLLOW, CHALLENGE_RECEIVED, CHALLENGE_DECLINED, CHALLENGE_ACCEPTED, WIZZ, OPPONENT_WAITING, QUESTION_REPORTED, TOPIC_UNPUBLISHED, TOPIC_MEMBER_ADDED, ACCOUNT_SUSPENDED, CHAT_MESSAGE,
    /** Au staff. */
    PLAYER_REPORTED, CONTENT_NOTICE_RECEIVED, PLAYER_REGISTERED;

    /** @param rematch l'invitation est une revanche */
    public NotificationCategory category(boolean rematch) {
        return switch (this) {
            case FOLLOW -> NotificationCategory.FOLLOW;
            case CHALLENGE_RECEIVED -> rematch ? NotificationCategory.REMATCH : NotificationCategory.ROOM;
            case CHALLENGE_DECLINED, CHALLENGE_ACCEPTED, WIZZ, OPPONENT_WAITING -> NotificationCategory.ROOM;
            case CHAT_MESSAGE -> NotificationCategory.MESSAGE;
            case QUESTION_REPORTED, TOPIC_UNPUBLISHED, TOPIC_MEMBER_ADDED -> NotificationCategory.QUESTION;
            case ACCOUNT_SUSPENDED, PLAYER_REPORTED, CONTENT_NOTICE_RECEIVED, PLAYER_REGISTERED -> NotificationCategory.ACCOUNT;
        };
    }

    /** Écrite quelles que soient les préférences. */
    public boolean mandatory() {
        return this == ACCOUNT_SUSPENDED || this == TOPIC_UNPUBLISHED || this == PLAYER_REPORTED || this == CONTENT_NOTICE_RECEIVED || this == PLAYER_REGISTERED;
    }

    /** Ne garde jamais son auteur : le signalant n'est pas révélé. */
    public boolean anonymous() {
        return this == QUESTION_REPORTED || this == PLAYER_REPORTED || this == CONTENT_NOTICE_RECEIVED;
    }

    /** Part aussi sur le téléphone. */
    public boolean pushed() {
        return this == CHALLENGE_RECEIVED || this == WIZZ || this == OPPONENT_WAITING || this == TOPIC_MEMBER_ADDED || this == CHAT_MESSAGE || this == PLAYER_REGISTERED;
    }
}
