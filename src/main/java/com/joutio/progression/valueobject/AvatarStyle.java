package com.joutio.progression.valueobject;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Le style d'un avatar. Premium les prête tous ; sans lui, un style lié à un article se porte si on possède l'article. */
public enum AvatarStyle {
    BASE(null),
    MICAH(Article.MICAH_AVATAR),
    LORELEI(null),
    NOTIONISTS(null);

    private final @Nullable Article article;

    AvatarStyle(@Nullable Article article) {
        this.article = article;
    }

    public static Optional<AvatarStyle> of(Article article) {
        return Arrays.stream(values()).filter(style -> style.article == article).findFirst();
    }

    public AvatarStyleState state(boolean premium, Set<Article> owned) {
        if (this == BASE || premium || article != null && owned.contains(article)) {
            return AvatarStyleState.AVAILABLE;
        }
        return article == null ? AvatarStyleState.PREMIUM_LOCKED : AvatarStyleState.REWARD_LOCKED;
    }
}
