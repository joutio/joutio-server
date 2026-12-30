package com.joutio.media.service;

import static com.joutio.media.MinioTestcontainersConfiguration.BASE_URL;
import static com.joutio.media.MinioTestcontainersConfiguration.BUCKET;
import static com.joutio.media.MinioTestcontainersConfiguration.holds;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.Images;
import com.joutio.media.MinioTestcontainersConfiguration;
import com.joutio.media.event.MediaEvent.MediaPurged;
import com.joutio.media.spi.ImageTrace;
import com.joutio.media.spi.ImageUsage;
import com.joutio.media.valueobject.AdminMediaStats;
import com.joutio.media.valueobject.UploadedMedia;
import com.joutio.shared.exception.Problem;
import java.awt.Color;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.moments.support.TimeMachine;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

@Import({TestcontainersConfiguration.class, MinioTestcontainersConfiguration.class})
@ApplicationModuleTest
@TestPropertySource(properties = "spring.modulith.moments.enable-time-machine=true")
class MediaInventoryServiceTests {

    @Autowired MediaInventoryService inventory;
    @Autowired MediaService media;
    @Autowired S3Client s3;
    @Autowired JdbcClient jdbc;
    /** Ce qu'un module affiche : media n'en connaît aucun. */
    @MockitoBean ImageUsage usage;
    /** Ce qu'une partie ou un signalement garde. */
    @MockitoBean ImageTrace trace;
    @MockitoSpyBean Clock clock;
    @MockitoSpyBean StorageService storage;
    @Autowired TimeMachine time;

    final List<String> shown = new ArrayList<>();
    final List<String> kept = new ArrayList<>();

    @BeforeEach
    void emptyStorage() {
        MinioTestcontainersConfiguration.emptyBucket(s3);
        jdbc.sql("delete from media_asset").update();
        shown.clear();
        kept.clear();
        when(trace.kept(org.mockito.ArgumentMatchers.anyCollection())).thenAnswer(call -> {
            Collection<String> urls = call.getArgument(0);
            return kept.stream().filter(urls::contains).toList();
        });
        when(usage.used(org.mockito.ArgumentMatchers.anyCollection())).thenAnswer(call -> {
            Collection<String> urls = call.getArgument(0);
            return shown.stream().filter(urls::contains).toList();
        });
        at(Duration.ZERO);
    }

    /** L'heure du serveur, décalée de celle du stockage. */
    void at(Duration later) {
        doAnswer(call -> Instant.now().plus(later)).when(clock).instant();
    }

    void anHourLater() {
        at(Duration.ofMinutes(61));
    }

    String object(String key) {
        s3.putObject(put -> put.bucket(BUCKET).key(key), RequestBody.fromString("abc"));
        return key;
    }

    UploadedMedia upload(AccountIdentifier uploader, int side) {
        return media.upload(uploader, Images.png(side, side, Color.RED), true, null, null);
    }

    static String key(UploadedMedia uploaded) {
        return uploaded.url().substring(BASE_URL.length());
    }

    static AccountIdentifier account() {
        return new AccountIdentifier(UUID.randomUUID());
    }

    @Test
    void anUnusedObjectIsPurged() {
        String orphan = object("uploads/orphan.jpg");
        anHourLater();
        assertThat(inventory.stats().orphanObjectCount()).isEqualTo(1);
        assertThat(inventory.purgeOrphans().deletedObjects()).isEqualTo(1);
        assertThat(holds(s3, orphan)).isFalse();
    }

    @Test
    void aBannerInUseIsNeverPurged() {
        String banner = object("uploads/banner.jpg");
        shown.add(BASE_URL + banner);
        anHourLater();
        assertThat(inventory.stats().orphanObjectCount()).isZero();
        var purge = inventory.purgeOrphans();
        assertThat(purge.deletedObjects()).isZero();
        assertThat(purge.skippedReferenced()).isEqualTo(1);
        assertThat(holds(s3, banner)).isTrue();
    }

    @Test
    void aFreshObjectIsNeverPurged() {
        String fresh = object("uploads/fresh.jpg");
        at(Duration.ofMinutes(59));
        assertThat(inventory.stats().orphanObjectCount()).isZero();
        assertThat(inventory.purgeOrphans().deletedObjects()).isZero();
        assertThat(holds(s3, fresh)).isTrue();
    }

    @Test
    void aSeedImageIsNeverAnOrphan() {
        String seed = object("wikipedia/seed.jpg");
        anHourLater();
        assertThat(inventory.purgeOrphans().deletedObjects()).isZero();
        assertThat(holds(s3, seed)).isTrue();
    }

    @Test
    void aRowWithoutItsObjectIsCountedAndPurged() {
        UploadedMedia uploaded = upload(account(), 20);
        s3.deleteObject(delete -> delete.bucket(BUCKET).key(key(uploaded)));
        assertThat(inventory.stats().danglingAssetCount()).isEqualTo(1);
        assertThat(inventory.purgeOrphans().deletedAssets()).isEqualTo(1);
        assertThat(inventory.stats().danglingAssetCount()).isZero();
    }

    @Test
    void anImageUnusedForSevenDaysIsPurgedWithItsRows() {
        UploadedMedia abandoned = upload(account(), 30);
        upload(account(), 30);
        at(Duration.ofDays(8));
        assertThat(inventory.stats().orphanObjectCount()).isEqualTo(1);
        var purge = inventory.purgeOrphans();
        assertThat(purge.deletedObjects()).isEqualTo(1);
        assertThat(purge.deletedAssets()).isEqualTo(2);
        assertThat(holds(s3, key(abandoned))).isFalse();
        assertThat(inventory.usage(0, 0).content()).isEmpty();
    }

    @Test
    void anUnusedImageIsKeptSevenDays() {
        UploadedMedia recent = upload(account(), 31);
        at(Duration.ofDays(6));
        assertThat(inventory.stats().orphanObjectCount()).isZero();
        assertThat(inventory.purgeOrphans().deletedObjects()).isZero();
        assertThat(holds(s3, key(recent))).isTrue();
    }

    @Test
    void sendingAnImageAgainPostponesItsPurge() {
        AccountIdentifier ada = account();
        UploadedMedia sent = upload(ada, 32);
        at(Duration.ofDays(6));
        assertThat(upload(ada, 32).id()).isEqualTo(sent.id());
        at(Duration.ofDays(8));
        assertThat(inventory.purgeOrphans().deletedObjects()).isZero();
        at(Duration.ofDays(14));
        assertThat(inventory.purgeOrphans().deletedObjects()).isEqualTo(1);
    }

    @Test
    void aRecentUploadKeepsTheImageOfAnotherPlayer() {
        upload(account(), 33);
        at(Duration.ofDays(6));
        UploadedMedia recent = upload(account(), 33);
        at(Duration.ofDays(8));
        assertThat(inventory.purgeOrphans().deletedAssets()).isZero();
        assertThat(holds(s3, key(recent))).isTrue();
    }

    @Test
    void anImageShownOrKeptIsNeverPurged() {
        UploadedMedia banner = upload(account(), 34);
        UploadedMedia played = upload(account(), 35);
        shown.add(banner.url());
        kept.add(played.url());
        at(Duration.ofDays(400));
        assertThat(inventory.stats().orphanObjectCount()).isZero();
        assertThat(inventory.purgeOrphans().deletedObjects()).isZero();
        assertThat(holds(s3, key(banner))).isTrue();
        assertThat(holds(s3, key(played))).isTrue();
    }

    /** Une partie ne retient pas l'image d'un compte supprimé, dont la ligne est partie. */
    @Test
    void aTraceDoesNotKeepAnObjectWithoutRow() {
        String orphan = object("uploads/left.jpg");
        kept.add(BASE_URL + orphan);
        anHourLater();
        assertThat(inventory.purgeOrphans().deletedObjects()).isEqualTo(1);
    }

    @Test
    void orphansArePurgedEveryDay() {
        String orphan = object("uploads/orphan.jpg");
        UploadedMedia abandoned = upload(account(), 36);
        at(Duration.ofDays(8));
        time.shiftBy(Duration.ofDays(1));
        await().atMost(Duration.ofSeconds(10)).until(() -> !holds(s3, orphan) && !holds(s3, key(abandoned)));
    }

    @Test
    void aStorageFailureWaitsForTheNextDay() {
        String orphan = object("uploads/orphan.jpg");
        anHourLater();
        doThrow(new Problem(HttpStatus.SERVICE_UNAVAILABLE, "urn:joutio:media:storageUnavailable", "down")).doCallRealMethod()
                .when(storage).list(any(), any(), anyInt());
        time.shiftBy(Duration.ofDays(1));
        verify(storage, timeout(5000)).list(any(), any(), anyInt());
        assertThat(holds(s3, orphan)).isTrue();
        time.shiftBy(Duration.ofDays(1));
        await().atMost(Duration.ofSeconds(10)).until(() -> !holds(s3, orphan));
    }

    @Test
    void aPurgeIsAnnouncedOnceAndOnlyIfItDeletes(PublishedEvents published) {
        inventory.purgeOrphans();
        assertThat(published.ofType(MediaPurged.class)).isEmpty();
        object("uploads/one.jpg");
        object("uploads/two.jpg");
        anHourLater();
        inventory.purgeOrphans();
        assertThat(published.ofType(MediaPurged.class)).containsExactly(new MediaPurged(2, 0));
    }

    @Test
    void aUsedObjectNeedsForce() {
        AccountIdentifier ada = account();
        UploadedMedia uploaded = upload(ada, 21);
        upload(account(), 21);
        shown.add(uploaded.url());
        assertThatThrownBy(() -> inventory.deleteObject(key(uploaded), false)).hasMessageContaining("urn:joutio:media:referenced");
        assertThat(holds(s3, key(uploaded))).isTrue();

        var deleted = inventory.deleteObject(key(uploaded), true);
        assertThat(deleted.deletedObjects()).isEqualTo(1);
        assertThat(deleted.deletedAssets()).isEqualTo(2);
        assertThat(holds(s3, key(uploaded))).isFalse();
        assertThat(inventory.usage(0, 0).content()).isEmpty();
    }

    @Test
    void anUnusedObjectIsDeletedWithoutForce() {
        UploadedMedia uploaded = upload(account(), 22);
        assertThat(inventory.deleteObject(key(uploaded), false).deletedObjects()).isEqualTo(1);
    }

    @Test
    void anUnknownObjectCannotBeDeleted() {
        assertThatThrownBy(() -> inventory.deleteObject("uploads/none.jpg", false)).hasMessageContaining("urn:joutio:media:objectNotFound");
        assertThatThrownBy(() -> inventory.deleteObject(" ", false)).hasMessageContaining("urn:joutio:media:invalidAdminRequest");
    }

    @Test
    void objectsAreListedWithTheirRowsAndUses() {
        AccountIdentifier ada = account();
        UploadedMedia uploaded = upload(ada, 23);
        object("wikipedia/seed.jpg");
        object("other.txt");
        shown.add(uploaded.url());
        shown.add(uploaded.url());

        var listed = inventory.inventory().objects();
        assertThat(listed).extracting(it -> it.origin()).containsExactlyInAnyOrder("UPLOAD", "SEED", "OTHER");
        assertThat(listed).filteredOn(it -> it.origin().equals("UPLOAD")).singleElement().satisfies(it -> {
            assertThat(it.uploaders()).containsExactly(ada);
            assertThat(it.assetCount()).isEqualTo(1);
            assertThat(it.referenceCount()).isEqualTo(2);
        });
    }

    @Test
    void statisticsScanEveryPageOfTheStorage() {
        IntStream.range(0, 1001).parallel().forEach(number -> object("wikipedia/" + number));
        object("uploads/orphan.jpg");
        upload(account(), 24);
        anHourLater();
        AdminMediaStats stats = inventory.stats();
        assertThat(stats.buckets()).extracting(it -> it.origin() + " " + it.count()).containsExactly("SEED 1001", "UPLOAD 2");
        assertThat(stats.assets().count()).isEqualTo(1);
        assertThat(stats.assets().owners()).isEqualTo(1);
        assertThat(stats.orphanObjectCount()).isEqualTo(1);
        assertThat(stats.orphanObjectBytes()).isEqualTo(3);
        assertThat(stats.danglingAssetCount()).isZero();
        assertThat(stats.truncated()).isFalse();
    }

    @Test
    void usageIsSortedByBytesAndPaged() {
        AccountIdentifier small = account();
        AccountIdentifier large = account();
        upload(small, 10);
        upload(large, 100);
        upload(large, 101);
        var first = inventory.usage(0, 1);
        assertThat(first.content()).extracting(it -> it.uploadedBy()).containsExactly(large);
        assertThat(first.content().getFirst().assetCount()).isEqualTo(2);
        assertThat(first.totalElements()).isEqualTo(2);
        assertThat(first.totalPages()).isEqualTo(2);
        assertThat(first.first()).isTrue();
        assertThat(inventory.usage(1, 1).content()).extracting(it -> it.uploadedBy()).containsExactly(small);
    }
}
