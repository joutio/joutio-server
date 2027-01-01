package com.joutio.screen.view;

import java.util.List;

/** Un signal du fil personnel : ce qui a changé, sans donnée. Le client relit les écrans visibles concernés. */
public record FeedSignal(Type type, List<String> ids) {

    public enum Type {
        ACCOUNT, CHALLENGES, MATCHMAKINGS, QUICK_MATCHES, ROOMS, CHATS, NOTIFICATIONS, PROFILE, SETTINGS, PROGRESSION, COLLECTION, FOLLOWS, BLOCKS, FOLLOWED_TOPICS, GAMES,
        GAME_GAINS, WORKSHOP, MODERATION
    }
}
