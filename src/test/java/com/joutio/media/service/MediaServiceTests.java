package com.joutio.media.service;

import static com.joutio.media.MinioTestcontainersConfiguration.holds;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.Images;
import com.joutio.media.MinioTestcontainersConfiguration;
import com.joutio.media.spi.ImageUsage;
import java.util.List;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.joutio.media.valueobject.UploadedMedia;
import java.awt.Color;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Import({TestcontainersConfiguration.class, MinioTestcontainersConfiguration.class})
@ApplicationModuleTest
class MediaServiceTests {

    @Autowired MediaService media;
    @Autowired JdbcClient jdbc;
    @MockitoSpyBean S3Client s3;
    @MockitoBean ImageUsage usage;

    AccountIdentifier ada;
    AccountIdentifier bob;

    @BeforeEach
    void newAccounts() {
        MinioTestcontainersConfiguration.emptyBucket(s3);
        ada = new AccountIdentifier(UUID.randomUUID());
        bob = new AccountIdentifier(UUID.randomUUID());
    }

    UploadedMedia upload(AccountIdentifier uploader, byte[] content) {
        return media.upload(uploader, content, true, "2026-11-15", null);
    }

    void refuses(byte[] content, boolean declared, String code) {
        assertThatThrownBy(() -> media.upload(ada, content, declared, null, null)).hasMessageContaining("urn:joutio:media:" + code);
    }

    long rows(AccountIdentifier uploader) {
        return jdbc.sql("select count(*) from media_asset where uploaded_by = ?").param(uploader.id()).query(Long.class).single();
    }

    static String key(UploadedMedia uploaded) {
        return uploaded.url().substring(MinioTestcontainersConfiguration.BASE_URL.length());
    }

    /** Des lignes déjà là, sans passer par le stockage. */
    void seedRows(int count, long size) {
        IntStream.range(0, count).forEach(number -> jdbc.sql("""
                insert into media_asset (id, object_key, url, content_type, size_bytes, width, height, sha256, uploaded_by, created_at, last_uploaded_at)
                values (?, ?, 'u', 'image/png', ?, 1, 1, ?, ?, now(), now())""")
                .params(UUID.randomUUID(), "uploads/" + number, size, "seed" + number, ada.id()).update());
    }

    @Test
    void anUploadIsStoredAndServedAtItsUrl() {
        UploadedMedia uploaded = upload(ada, Images.png(20, 10, Color.RED));
        assertThat(uploaded.url()).startsWith(MinioTestcontainersConfiguration.BASE_URL + "uploads/").endsWith(".jpg");
        assertThat(uploaded.width()).isEqualTo(20);
        var object = s3.headObject(head -> head.bucket(MinioTestcontainersConfiguration.BUCKET).key(key(uploaded)));
        assertThat(object.cacheControl()).isEqualTo("public, max-age=31536000, immutable");
        assertThat(object.contentType()).isEqualTo("image/jpeg");
        assertThat(object.contentLength()).isEqualTo(uploaded.sizeBytes());
        assertThat(jdbc.sql("select terms_version from media_asset where id = ?").param(uploaded.id().id()).query(String.class).single())
                .isEqualTo("2026-11-15");
    }

    @Test
    void anUploadWithoutRightsDeclarationIsRefused() {
        refuses(null, false, "rightsNotDeclared");
    }

    @Test
    void aMissingFileIsRefused() {
        refuses(null, true, "fileMissing");
        refuses(new byte[0], true, "fileMissing");
    }

    @Test
    void aFileOverFiveMegabytesIsRefused() {
        refuses(new byte[5 * 1024 * 1024 + 1], true, "tooLarge");
    }

    @Test
    void anythingButJpegAndPngIsRefused() {
        refuses(Images.gif(), true, "unsupportedFormat");
    }

    @Test
    void anUnreadableImageIsRefused() {
        refuses(Images.claiming(9000, 10), true, "invalidImage");
    }

    @Test
    void aPlayerKeepsAtMostTwoHundredImages() {
        seedRows(200, 1);
        refuses(Images.png(5, 5, Color.RED), true, "quotaExceeded");
    }

    @Test
    void aPlayerKeepsAtMostAHundredMegabytes() {
        seedRows(1, 100L * 1024 * 1024);
        refuses(Images.png(5, 5, Color.RED), true, "quotaExceeded");
    }

    @Test
    void aBrokenStorageIsReportedAndLeavesNoRow() {
        doThrow(SdkClientException.create("down")).when(s3).putObject(any(PutObjectRequest.class), any(software.amazon.awssdk.core.sync.RequestBody.class));
        doThrow(SdkClientException.create("down")).when(s3).putObject(org.mockito.ArgumentMatchers.<Consumer<PutObjectRequest.Builder>>any(),
                any(software.amazon.awssdk.core.sync.RequestBody.class));
        refuses(Images.png(5, 5, Color.RED), true, "storageUnavailable");
        assertThat(rows(ada)).isZero();
    }

    @Test
    void theSameImageIsStoredOnce() {
        byte[] image = Images.png(12, 12, Color.GREEN);
        assertThat(upload(ada, image).id()).isEqualTo(upload(ada, image).id());
        assertThat(rows(ada)).isEqualTo(1);

        byte[] other = Images.png(13, 13, Color.GREEN);
        var ids = IntStream.range(0, 8).mapToObj(it -> CompletableFuture.supplyAsync(() -> upload(bob, other).id())).toList();
        assertThat(ids.stream().map(CompletableFuture::join).distinct()).hasSize(1);
        assertThat(rows(bob)).isEqualTo(1);
    }

    @Test
    void aSharedImageSurvivesTheAccount(Scenario scenario) {
        UploadedMedia shared = upload(ada, Images.png(15, 15, Color.RED));
        upload(bob, Images.png(15, 15, Color.RED));
        UploadedMedia own = upload(ada, Images.png(16, 16, Color.RED));
        scenario.publish(new AccountDeleted(ada)).andWaitForStateChange(() -> !holds(s3, key(own)), gone -> gone);
        assertThat(rows(ada)).isZero();
        assertThat(rows(bob)).isEqualTo(1);
        assertThat(holds(s3, key(shared))).isTrue();
    }

    @Test
    void anImageShownElsewhereSurvivesTheAccount(Scenario scenario) {
        UploadedMedia shown = upload(ada, Images.png(18, 18, Color.RED));
        UploadedMedia own = upload(ada, Images.png(19, 19, Color.RED));
        given(usage.shownWithout(anyCollection(), eq(ada))).willReturn(List.of(shown.url()));
        scenario.publish(new AccountDeleted(ada)).andWaitForStateChange(() -> !holds(s3, key(own)), gone -> gone);
        assertThat(rows(ada)).isZero();
        assertThat(holds(s3, key(shown))).isTrue();
    }

    @Test
    void aStorageFailureDoesNotKeepTheAccount(Scenario scenario) {
        UploadedMedia own = upload(ada, Images.png(17, 17, Color.RED));
        doThrow(SdkClientException.create("down")).when(s3).deleteObject(org.mockito.ArgumentMatchers.<Consumer<DeleteObjectRequest.Builder>>any());
        scenario.publish(new AccountDeleted(ada)).andWaitForStateChange(() -> rows(ada), count -> count == 0);
        await().untilAsserted(() -> assertThat(jdbc.sql("select count(*) from event_publication where completion_date is null and serialized_event like ?")
                .param("%" + ada.id() + "%").query(Long.class).single()).isZero());
        assertThat(holds(s3, key(own))).isTrue();
    }
}
