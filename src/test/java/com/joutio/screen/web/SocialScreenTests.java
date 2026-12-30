package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.player.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class SocialScreenTests extends PlayersScreenTestSupport {

    @Test
    void aFollowIsVisibleAtOnce() throws Exception {
        PlayerIdentifier ada = player();
        String pseudonym = unique("Bob");
        PlayerIdentifier bob = player(pseudonym);
        follows.follow(ada, bob);

        JsonNode social = screen(ada, "social");

        assertThat(social.path("tab").asString()).isEqualTo("FOLLOWING");
        assertThat(social.path("following").asInt()).isEqualTo(1);
        assertThat(social.path("followers").asInt()).isZero();
        JsonNode row = social.path("players").path("content").path(0);
        assertThat(row.path("player").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(row.path("presence").asString()).isEqualTo("OFFLINE");
    }

    @Test
    void theFollowersTabListsTheLatestFirstWithBothCounts() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier first = player();
        PlayerIdentifier second = player();
        follows.follow(first, ada);
        follows.follow(second, ada);
        follows.follow(ada, first);

        JsonNode social = screen(ada, "social?tab=FOLLOWERS&size=1");

        assertThat(social.path("followers").asInt()).isEqualTo(2);
        assertThat(social.path("following").asInt()).isEqualTo(1);
        assertThat(social.path("players").path("totalElements").asInt()).isEqualTo(2);
        assertThat(social.path("players").path("content").path(0).path("player").path("playerId").asString())
                .isEqualTo(second.id().toString());
    }

    @Test
    void theOldestFollowsComeFirstOnDemand() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier first = player();
        follows.follow(ada, first);
        follows.follow(ada, player());

        JsonNode social = screen(ada, "social?sort=OLDEST&size=1");

        assertThat(social.path("players").path("content").path(0).path("player").path("playerId").asString())
                .isEqualTo(first.id().toString());
    }

    @Test
    void aSearchKeepsTheNamesOfTheTabAndBothCounts() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier zelie = player(unique("Zelie"));
        PlayerIdentifier marc = player(unique("Marc"));
        follows.follow(ada, zelie);
        follows.follow(ada, marc);
        follows.follow(marc, ada);

        JsonNode found = screen(ada, "social?q=ZEL");
        assertThat(found.path("following").asInt()).isEqualTo(2);
        assertThat(found.path("players").path("totalElements").asInt()).isEqualTo(1);
        assertThat(found.path("players").path("content").path(0).path("player").path("playerId").asString()).isEqualTo(zelie.id().toString());
        assertThat(screen(ada, "social?tab=FOLLOWERS&q=zel").path("players").path("content")).isEmpty();
        assertThat(screen(ada, "social?tab=FOLLOWERS&q=marc").path("players").path("totalElements").asInt()).isEqualTo(1);
        assertThat(screen(ada, "social?q=%").path("players").path("content")).isEmpty();
        assertThat(screen(ada, "social?q= ").path("players").path("totalElements").asInt()).isEqualTo(2);
    }

    @Test
    void aFollowedPlayerWithoutProfileIsLeftOut() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier gone = player();
        follows.follow(ada, gone);
        jdbc.sql("delete from player where id = ?").param(gone.id()).update();

        assertThat(screen(ada, "social").path("players").path("content")).isEmpty();
    }
}
