package com.joutio.progression.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.ArticleOrigin;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PossessionTests {

    @Test
    void theSameOriginKeepsItsFirstDate() {
        Instant first = Instant.parse("2026-12-01T12:00:00Z");
        Possession possession = new Possession(new PlayerIdentifier(UUID.randomUUID()), Article.MICAH_AVATAR, ArticleOrigin.BADGE, first);
        possession.alsoFrom(ArticleOrigin.BADGE, first.plusSeconds(60));
        assertThat(possession.getOrigins()).containsOnlyKeys(ArticleOrigin.BADGE).containsValue(first);
    }
}
