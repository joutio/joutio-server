package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class SessionScreenTests extends PlayersScreenTestSupport {

    @Test
    void aPlayerEntersWithTheirCardLanguageAndPremium() throws Exception {
        String pseudonym = unique("Mel");
        PlayerIdentifier me = player(pseudonym);
        players.updateLanguage(me, Language.EN);
        accounts.grantPremium(new AccountIdentifier(me.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);

        JsonNode session = screen(me, "session");

        assertThat(session.path("player").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(session.path("language").asString()).isEqualTo("en");
        assertThat(session.path("premium").isObject()).isTrue();
        assertThat(session.path("premium").path("until").isNull()).isTrue();
    }

    @Test
    void theSessionSaysWhoIsStaff() throws Exception {
        PlayerIdentifier me = player();
        assertThat(screen(me, "session").path("staff").asBoolean(true)).isFalse();

        accounts.grantStaff(new AccountIdentifier(me.id()));

        assertThat(screen(me, "session").path("staff").asBoolean()).isTrue();
    }

    @Test
    void aNewAccountHasNoPlayerYet() throws Exception {
        PlayerIdentifier me = player();
        // Le profil s'écrit après le compte : entre les deux, il n'existe pas.
        jdbc.sql("delete from player where id = ?").param(me.id()).update();

        JsonNode session = screen(me, "session");

        assertThat(session.path("player").isNull()).isTrue();
        assertThat(session.path("language").asString()).isEqualTo("fr");
        assertThat(session.path("premium").isNull()).isTrue();
    }
}
