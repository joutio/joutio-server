package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.valueobject.Bio;
import com.joutio.collection.service.LoadoutService;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.ZoneOffset;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

class PlayerScreenTests extends PlayersScreenTestSupport {

    @Autowired BlockService blocks;
    @Autowired LoadoutService loadouts;

    @Test
    void theSheetShowsTheRelationThePresenceAndTheirLastDuels() throws Exception {
        PlayerIdentifier ada = player();
        String pseudonym = unique("Bob");
        PlayerIdentifier bob = player(pseudonym);
        TopicIdentifier rome = topic("Rome");
        players.updateBio(bob, new Bio("Incollable sur Rome."));
        follows.follow(ada, bob);
        wonBy(ada, bob, rome);
        wonBy(bob, ada, rome);
        wonBy(ada, player(), rome);
        settled();
        Instant seen = Instant.now().minus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        jdbc.sql("insert into visit (id, player, last_seen_at, version) values (?, ?, ?, 0)")
                .params(UUID.randomUUID(), bob.id(), seen.atOffset(ZoneOffset.UTC)).update();

        JsonNode sheet = screen(ada, "players/{id}", bob.id());

        assertThat(sheet.path("player").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(sheet.path("bio").asString()).isEqualTo("Incollable sur Rome.");
        assertThat(sheet.path("following").asBoolean()).isTrue();
        assertThat(sheet.path("blocked").asBoolean()).isFalse();
        assertThat(sheet.path("presence").asString()).isEqualTo("OFFLINE");
        assertThat(sheet.path("lastSeenAt").asString()).isEqualTo(seen.toString());
        assertThat(sheet.path("rating").asInt()).isPositive();
        assertThat(sheet.path("headToHead").path("played").asInt()).isEqualTo(2);
        assertThat(sheet.path("headToHead").path("wins").asInt()).isEqualTo(1);
        assertThat(sheet.path("headToHead").path("losses").asInt()).isEqualTo(1);
        assertThat(sheet.path("recentGames")).extracting(it -> it.path("outcome").asString()).containsExactly("LOSS", "WIN");
    }

    @Test
    void onlyTheTenLatestDuelsAgainstThemAreShown() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        TopicIdentifier rome = topic("Rome");
        for (int i = 0; i < 11; i++) {
            wonBy(ada, bob, rome);
        }

        assertThat(screen(ada, "players/{id}", bob.id()).path("recentGames")).hasSize(10);
    }

    @Test
    void aDeletedPlayerIsNotFound() {
        PlayerIdentifier ada = player();
        PlayerIdentifier gone = player();
        jdbc.sql("delete from player where id = ?").param(gone.id()).update();

        assertThat(get(ada, "players/{id}", gone.id())).hasStatus(HttpStatus.NOT_FOUND).bodyJson()
                .extractingPath("$.type").isEqualTo("urn:joutio:profile:notFound");
    }

    @Test
    void theirWornTitleIsTheOneTheTopicWroteInMyLanguage() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        TopicIdentifier rome = topic("Rome");
        title(topicGames(bob, rome, 1, 10), "FER", Instant.now());
        customTitle(rome, "FR", "FER", "Plébéien");
        customTitle(rome, "EN", "FER", "Plebeian");
        loadouts.wearTitle(bob, new WornTitle(rome, TitleTier.FER));

        assertThat(screen(ada, "players/{id}", bob.id()).path("equippedTitle").path("title").asString()).isEqualTo("Plébéien");
        players.updateLanguage(ada, Language.EN);
        assertThat(screen(ada, "players/{id}", bob.id()).path("equippedTitle").path("title").asString()).isEqualTo("Plebeian");
    }

    @Test
    void beingBlockedIsNotShown() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        blocks.block(bob, ada);

        assertThat(screen(ada, "players/{id}", bob.id()).path("blocked").asBoolean()).isFalse();
        assertThat(screen(bob, "players/{id}", ada.id()).path("blocked").asBoolean()).isTrue();
    }
}
