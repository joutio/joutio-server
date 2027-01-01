package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.game.GameFixtures;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.UUID;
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

        assertThat(social.path("tab").asString()).isEqualTo("ALL");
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

    /** Le suivi mutuel compte une fois, à la date du mien. */
    @Test
    void allThePlayersListsBothSidesAndAMutualFollowOnce() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier mutual = player(unique("Mutual"));
        PlayerIdentifier follower = player(unique("Follower"));
        PlayerIdentifier followed = player(unique("Followed"));
        follows.follow(ada, mutual);
        follows.follow(follower, ada);
        follows.follow(ada, followed);
        follows.follow(mutual, ada);
        connect(follower);

        assertThat(ids(screen(ada, "social?sort=RECENT"))).containsExactly(followed.id().toString(), follower.id().toString(), mutual.id().toString());
        assertThat(ids(screen(ada, "social"))).containsExactly(follower.id().toString(), followed.id().toString(), mutual.id().toString());
        assertThat(screen(ada, "social").path("players").path("totalElements").asInt()).isEqualTo(3);
        assertThat(ids(screen(ada, "social?q=follower"))).containsExactly(follower.id().toString());
    }

    private static List<String> ids(JsonNode social) {
        return social.path("players").path("content").valueStream().map(it -> it.path("player").path("playerId").asString()).toList();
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

    /** De la place d'une autre instance : la connexion est en base, aucune prise ici. */
    void connect(PlayerIdentifier player) {
        UUID visit = UUID.randomUUID();
        jdbc.sql("insert into visit (id, player, version) values (?, ?, 0)").params(visit, player.id()).update();
        jdbc.sql("insert into connection (id, visit_id, server) select ?, ?, id from server order by alive_at desc limit 1").params(UUID.randomUUID(), visit).update();
    }

    @Test
    void thePlayersAvailableComeFirstThenTheLatestFollowed() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier playing = player();
        PlayerIdentifier free = player();
        PlayerIdentifier gone = player();
        PlayerIdentifier goneLater = player();
        List.of(playing, free, gone, goneLater).forEach(player -> follows.follow(ada, player));
        connect(playing);
        connect(free);
        games.create(played(topic("Rome")), GameFixtures.opponents(playing, player()), GameFixtures.questions());

        JsonNode social = screen(ada, "social");

        assertThat(social.path("players").path("content").valueStream().map(it -> it.path("player").path("playerId").asString()))
                .containsExactly(free.id().toString(), playing.id().toString(), goneLater.id().toString(), gone.id().toString());
        assertThat(social.path("players").path("content").valueStream().map(it -> it.path("presence").asString()))
                .containsExactly("ONLINE", "IN_GAME", "OFFLINE", "OFFLINE");
        assertThat(screen(ada, "social?size=1&page=1").path("players").path("content").path(0).path("player").path("playerId").asString())
                .isEqualTo(playing.id().toString());
        assertThat(screen(ada, "social?sort=OLDEST&size=1").path("players").path("content").path(0).path("player").path("playerId").asString())
                .isEqualTo(playing.id().toString());
        assertThat(screen(ada, "social?sort=RECENT&size=1").path("players").path("content").path(0).path("player").path("playerId").asString())
                .isEqualTo(goneLater.id().toString());
    }

    @Test
    void aRowSaysWhenAnAbsentPlayerWasLastSeen() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier here = player();
        PlayerIdentifier gone = player();
        PlayerIdentifier never = player();
        List.of(never, gone, here).forEach(player -> follows.follow(ada, player));
        connect(here);
        jdbc.sql("update visit set last_seen_at = now() where player = ?").param(here.id()).update();
        jdbc.sql("insert into visit (id, player, last_seen_at, version) values (?, ?, '2026-12-01T10:00:00Z', 0)").params(UUID.randomUUID(), gone.id()).update();

        assertThat(screen(ada, "social").path("players").path("content").valueStream().map(it -> it.path("lastSeenAt").asString("")))
                .containsExactly("", "2026-12-01T10:00:00Z", "");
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
