package com.joutio.media.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.identifier.MediaAssetIdentifier;
import com.joutio.media.valueobject.NormalizedImage;
import com.joutio.media.valueobject.RightsDeclaration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MediaAssetTests {

    final Instant now = Instant.parse("2026-12-24T10:00:00Z");

    @Test
    void anUploadIsStoredUnderTheKeyOfItsDigest() {
        NormalizedImage image = new NormalizedImage(new byte[3], NormalizedImage.PNG, 4, 5, "0123456789abcdef".repeat(4));
        MediaAsset asset = new MediaAsset(new MediaAssetIdentifier(UUID.randomUUID()), new AccountIdentifier(UUID.randomUUID()), image,
                "http://media/x", null, now);
        assertThat(asset.getObjectKey()).isEqualTo("uploads/0123456789abcdef.png");
        assertThat(asset.getSizeBytes()).isEqualTo(3);
        assertThat(asset.getCreatedAt()).isEqualTo(now);
    }

    @Test
    void aRightsDeclarationTrimsAndBoundsItsTexts() {
        RightsDeclaration declaration = new RightsDeclaration(now, " " + "v".repeat(40), "n".repeat(300));
        assertThat(declaration.termsVersion()).hasSize(32);
        assertThat(declaration.sourceNote()).hasSize(255);
        assertThat(new RightsDeclaration(now, " ", null).termsVersion()).isNull();
    }
}
