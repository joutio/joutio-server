package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.screen.configuration.ShareProperties;
import java.util.List;
import org.junit.jupiter.api.Test;

class AppLinkControllerTests {

    @Test
    void blankApplicationsAndFingerprintsAreLeftOut() {
        AppLinkController links = new AppLinkController(new ShareProperties("https://app.joutio.com", "https://apps.apple.com/app/id1",
                "com.joutio.app", List.of("TEAM.com.joutio.app", " "), List.of("AB:CD", ""), "https://joutio.com/og.png"));

        assertThat(links.appleAppSiteAssociation().getBody().applinks().details().getFirst().appIds())
                .containsExactly("TEAM.com.joutio.app");
        assertThat(links.assetLinks().getBody().getFirst().target().sha256CertFingerprints()).containsExactly("AB:CD");
    }
}
