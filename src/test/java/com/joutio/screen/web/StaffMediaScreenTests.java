package com.joutio.screen.web;

import static com.joutio.media.MinioTestcontainersConfiguration.BUCKET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.jayway.jsonpath.JsonPath;
import com.joutio.TestcontainersConfiguration;
import com.joutio.game.GameFixtures;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.media.Images;
import com.joutio.media.MinioTestcontainersConfiguration;
import com.joutio.media.service.MediaService;
import com.joutio.media.valueobject.UploadedMedia;
import com.joutio.moderation.service.BugReportService;
import com.joutio.moderation.valueobject.BugDescription;
import com.joutio.moderation.valueobject.BugPlatform;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.Banner;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import java.awt.Color;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/** Modération › Médias, vue d'un client HTTP : chercher, filtrer, trier et compter les images stockées. */
@Import({TestcontainersConfiguration.class, MinioTestcontainersConfiguration.class})
@SpringBootTest
@AutoConfigureMockMvc
class StaffMediaScreenTests {

    @Autowired MockMvcTester mvc;
    @Autowired BugReportService bugs;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired MediaService media;
    @Autowired TopicService topics;
    @Autowired GameService games;
    @Autowired S3Client s3;
    @Autowired JdbcClient jdbc;

    final UUID ada = UUID.randomUUID();
    String pseudonym;
    String uploaded;
    String orphan = "uploads/orphan.jpg";
    String seed = "wikipedia/seed.jpg";

    @BeforeEach
    void threeStoredImages() throws Exception {
        MinioTestcontainersConfiguration.emptyBucket(s3);
        jdbc.sql("delete from media_asset").update();
        accounts.register(new AccountIdentifier(ada), new Email(ada + "@joutio.test"), null);
        await().atMost(Duration.ofSeconds(5)).until(() -> players.find(new PlayerIdentifier(ada)).isPresent());
        accounts.grantStaff(new AccountIdentifier(ada));
        pseudonym = players.find(new PlayerIdentifier(ada)).orElseThrow().getPseudonym().pseudonym();
        object(seed, 5000);
        nextSecond();
        object(orphan, 10);
        nextSecond();
        UploadedMedia sent = media.upload(new AccountIdentifier(ada), Images.png(40, 40, Color.RED), true, null, null);
        uploaded = sent.url().substring(MinioTestcontainersConfiguration.BASE_URL.length());
    }

    @Test
    void theMostRecentComeFirstWithTheirUploaders() throws Exception {
        MvcTestResult answer = list("");

        assertThat(answer).hasStatusOk();
        assertThat(keys(answer)).containsExactly(uploaded, orphan, seed);
        assertThat(read(answer, "$.media.totalElements")).isEqualTo("3");
        assertThat(read(answer, "$.media.content[0].uploaders[0].player.pseudonym")).isEqualTo(pseudonym);
        assertThat(read(answer, "$.media.content[0].origin")).isEqualTo("UPLOAD");
        assertThat(read(answer, "$.truncated")).isEqualTo("false");
    }

    @Test
    void theImagesAreSortedByDateOrByWeight() throws Exception {
        assertThat(keys(list("?sort=OLDEST"))).containsExactly(seed, orphan, uploaded);
        assertThat(keys(list("?sort=HEAVIEST")).getFirst()).isEqualTo(seed);
    }

    @Test
    void theFiltersAddUp() throws Exception {
        assertThat(keys(list("?origin=UPLOAD"))).containsExactly(uploaded, orphan);
        assertThat(keys(list("?unused=true"))).hasSize(3);
        assertThat(keys(list("?origin=UPLOAD&unused=true&q=ORPHAN"))).containsExactly(orphan);
        assertThat(keys(list("?origin=UPLOAD&q=ORPHAN"))).containsExactly(orphan);
    }

    @Test
    void anImageSaysWhereItIsShown() throws Exception {
        PlayerIdentifier me = new PlayerIdentifier(ada);
        // Une image à lui : l'adresse d'un envoi vient de son contenu, et sa bannière resterait aux autres tests.
        String url = media.upload(new AccountIdentifier(ada), Images.png(50, 50, Color.GREEN), true, null, null).url();
        String shown = url.substring(MinioTestcontainersConfiguration.BASE_URL.length());
        String name = "Karnak-" + ada.toString().substring(0, 8);
        TopicIdentifier topic = topics.create(me);
        topics.rename(topic, me, Language.FR, new TopicName(name));
        topics.changePictogram(topic, me, url);
        players.updateBanner(me, new Banner(url));

        MvcTestResult answer = admin("/api/admin/screens/media/object?key=" + shown);

        assertThat(read(answer, "$.places[*].use")).isEqualTo("[\"PROFILE_BANNER\",\"PICTOGRAM\"]");
        assertThat(read(answer, "$.places[0].player.pseudonym")).isEqualTo(pseudonym);
        assertThat(read(answer, "$.places[1].topic.name")).isEqualTo(name);
        assertThat(keys(list("?uses=PICTOGRAM"))).containsExactly(shown);
        assertThat(keys(list("?uses=QUESTION,TOPIC_BANNER"))).isEmpty();
        assertThat(keys(list("?uses=PROFILE_BANNER&unused=true"))).containsExactlyInAnyOrder(shown, uploaded, orphan, seed);
        assertThat(keys(list("?unused=true"))).containsExactly(uploaded, orphan, seed);
        assertThat(keys(list("?q=" + name.toLowerCase()))).containsExactly(shown);
    }

    @Test
    void theScreenshotOfABugIsNotUnused() throws Exception {
        String url = media.upload(new AccountIdentifier(ada), Images.png(50, 90, Color.PINK), true, null, null).url();
        String kept = url.substring(MinioTestcontainersConfiguration.BASE_URL.length());
        bugs.report(new PlayerIdentifier(ada), new BugDescription("Le bouton Jouer ne répond plus."), BugPlatform.WEB, null, null, null, url);

        assertThat(read(admin("/api/admin/screens/media/object?key=" + kept), "$.traces")).isEqualTo("[\"REPORT\"]");
        assertThat(keys(list("?unused=true"))).containsExactly(uploaded, orphan, seed);
    }

    @Test
    void anImageKeptByAGameIsNotUnused() throws Exception {
        String url = media.upload(new AccountIdentifier(ada), Images.png(60, 60, Color.ORANGE), true, null, null).url();
        String kept = url.substring(MinioTestcontainersConfiguration.BASE_URL.length());
        games.create(new PlayedTopic(GameFixtures.HISTORY, Map.of(Language.FR, new TopicName("Histoire")), TopicCategory.HISTORY, url, null, false,
                Set.of()), GameFixtures.opponents(GameFixtures.ADA, GameFixtures.BOB), GameFixtures.questions());

        MvcTestResult answer = admin("/api/admin/screens/media/object?key=" + kept);

        assertThat(read(answer, "$.places")).isEqualTo("[]");
        assertThat(read(answer, "$.traces")).isEqualTo("[\"GAME\"]");
        assertThat(keys(list("?unused=true"))).containsExactly(uploaded, orphan, seed);
        assertThat(keys(list(""))).contains(kept);
    }

    @Test
    void aStarterPictogramIsAStarterImage() throws Exception {
        String pictogram = "pictogrammes/drapeaux.svg";
        object(pictogram, 20);

        assertThat(keys(list("?origin=SEED"))).containsExactlyInAnyOrder(seed, pictogram);
    }

    @Test
    void theSearchReadsTheUploadersPseudonymToo() throws Exception {
        assertThat(keys(list("?q=" + pseudonym.toUpperCase()))).containsExactly(uploaded);
    }

    @Test
    void anImageOfADeletedAccountHasNoUploaderCard() throws Exception {
        UploadedMedia gone = media.upload(new AccountIdentifier(UUID.randomUUID()), Images.png(30, 30, Color.BLUE), true, null, null);
        String key = gone.url().substring(MinioTestcontainersConfiguration.BASE_URL.length());

        MvcTestResult answer = admin("/api/admin/screens/media/object?key=" + key);

        assertThat(answer).bodyJson().extractingPath("$.uploaders[0].player").isNull();
    }

    @Test
    void theCountAndThePagesCoverWhatTheFiltersKeep() throws Exception {
        MvcTestResult second = list("?size=2&page=1");

        assertThat(keys(second)).containsExactly(seed);
        assertThat(read(second, "$.media.totalElements")).isEqualTo("3");
        assertThat(read(second, "$.media.totalPages")).isEqualTo("2");
    }

    @Test
    void oneImageIsReadByItsKey() throws Exception {
        MvcTestResult answer = admin("/api/admin/screens/media/object?key=" + uploaded);

        assertThat(answer).hasStatusOk();
        assertThat(read(answer, "$.key")).isEqualTo(uploaded);
        assertThat(admin("/api/admin/screens/media/object?key=uploads/none.jpg")).hasStatus(404);
    }

    @Test
    void theUsageGoesFromTheHeaviestPlayerToTheLightest() throws Exception {
        UUID gone = UUID.randomUUID();
        jdbc.sql("""
                insert into media_asset (id, object_key, url, content_type, size_bytes, width, height, sha256, uploaded_by, created_at, last_uploaded_at)
                select ?, 'uploads/gone.jpg', url, content_type, size_bytes + 1000000, width, height, sha256, ?, created_at, last_uploaded_at from media_asset
                """).params(UUID.randomUUID(), gone).update();

        MvcTestResult answer = admin("/api/admin/screens/media/usage?size=1");
        MvcTestResult next = admin("/api/admin/screens/media/usage?size=1&page=1");

        assertThat(answer).hasStatusOk();
        assertThat(read(answer, "$.totalElements")).isEqualTo("2");
        assertThat(read(answer, "$.content[0].playerId")).isEqualTo(gone.toString());
        assertThat(JsonPath.<Object>read(answer.getResponse().getContentAsString(), "$.content[0].player")).isNull();
        assertThat(read(next, "$.content[0].player.pseudonym")).isEqualTo(pseudonym);
        assertThat(read(next, "$.content[0].images")).isEqualTo("1");
    }

    private void object(String key, int size) {
        s3.putObject(put -> put.bucket(BUCKET).key(key), RequestBody.fromBytes(new byte[size]));
    }

    /** Le stockage date ses objets à la seconde. */
    private static void nextSecond() throws InterruptedException {
        Thread.sleep(1100);
    }

    private MvcTestResult list(String query) {
        return admin("/api/admin/screens/media/objects" + query);
    }

    private MvcTestResult admin(String path) {
        return mvc.get().uri(path)
                .with(jwt().jwt(it -> it.subject(ada.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .exchange();
    }

    private static List<String> keys(MvcTestResult result) throws UnsupportedEncodingException {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.media.content[*].key");
    }

    private static String read(MvcTestResult result, String path) throws UnsupportedEncodingException {
        return JsonPath.read(result.getResponse().getContentAsString(), path).toString();
    }
}
