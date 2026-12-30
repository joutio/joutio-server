package com.joutio.player.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.repository.Players;
import com.joutio.player.valueobject.Banner;
import com.joutio.player.valueobject.Pseudonym;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.DIRECT_DEPENDENCIES)
class PlayerImageUsageServiceTests {

    @Autowired PlayerImageUsageService usage;
    @Autowired Players players;

    @Test
    void aBannerShownByAProfileIsUsed() {
        PlayerIdentifier ada = new PlayerIdentifier(UUID.randomUUID());
        String banner = "http://media/" + ada.id();
        players.save(new Player(ada, new Pseudonym("u" + ada.id().toString().substring(0, 8))).updateBanner(new Banner(banner)));
        assertThat(usage.used(List.of(banner, "http://media/unused"))).containsExactly(banner);
        assertThat(usage.shownWithout(List.of(banner), new AccountIdentifier(ada.id()))).isEmpty();
        assertThat(usage.shownWithout(List.of(banner), new AccountIdentifier(UUID.randomUUID()))).containsExactly(banner);
    }
}
