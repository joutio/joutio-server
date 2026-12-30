package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.SocialProvider;
import com.joutio.notification.service.NotificationPreferencesService;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.screen.service.SettingsScreenService;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class SettingsScreenTests extends PlayersScreenTestSupport {

    @Autowired NotificationPreferencesService preferences;
    @Autowired BlockService blocks;
    @Autowired SettingsScreenService settings;

    @Test
    void theSettingsGatherTheAccountTheSettingsAndTheNotificationPreferences() throws Exception {
        PlayerIdentifier me = player();
        accounts.link(new AccountIdentifier(me.id()), SocialProvider.GOOGLE);
        accounts.updateBirthDate(new AccountIdentifier(me.id()), LocalDate.of(2000, 5, 17));
        players.updateLanguage(me, Language.EN);
        players.updateAutoTrain(me, false);
        preferences.disable(me, NotificationCategory.ROOM);

        JsonNode screen = screen(me, "settings");

        assertThat(screen.path("email").asString()).isEqualTo(me.id() + "@joutio.test");
        assertThat(screen.path("linkedSocialAccounts")).extracting(JsonNode::asString).containsExactly("GOOGLE");
        assertThat(screen.path("birthDate").asString()).isEqualTo("2000-05-17");
        assertThat(screen.path("premium").isNull()).isTrue();
        assertThat(screen.path("language").asString()).isEqualTo("en");
        assertThat(screen.path("autoTrainOnTimeout").asBoolean()).isFalse();
        assertThat(screen.path("disabledNotificationCategories")).extracting(JsonNode::asString).containsExactly("ROOM");
    }

    @Test
    void anUnknownAccountIsNotFound() {
        assertThatThrownBy(() -> settings.settings(new PlayerIdentifier(UUID.randomUUID())))
                .isInstanceOfSatisfying(Problem.class, problem ->
                        assertThat(problem.getBody().getType()).hasToString("urn:joutio:user:notFound"));
    }

    @Test
    void theBlockedPlayersAreTheMostRecentFirst() throws Exception {
        PlayerIdentifier me = player();
        String first = unique("Eve");
        String second = unique("Mal");
        blocks.block(me, player(first));
        blocks.block(me, player(second));
        blocks.block(player(), me);

        JsonNode page = screen(me, "settings/blocked?size=1").path("players");

        assertThat(page.path("totalElements").asInt()).isEqualTo(2);
        assertThat(page.path("content").path(0).path("player").path("pseudonym").asString()).isEqualTo(second);
        assertThat(screen(me, "settings/blocked?size=1&page=1").path("players").path("content").path(0)
                .path("player").path("pseudonym").asString()).isEqualTo(first);
    }
}
