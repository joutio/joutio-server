package com.joutio.media.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.media.Images;
import com.joutio.media.MinioTestcontainersConfiguration;
import java.awt.Color;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import com.jayway.jsonpath.JsonPath;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import software.amazon.awssdk.services.s3.S3Client;

/** L'envoi et l'administration des images, vus par HTTP. */
@Import({TestcontainersConfiguration.class, MinioTestcontainersConfiguration.class})
@SpringBootTest
@AutoConfigureMockMvc
class MediaControllerTests {

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;
    @Autowired S3Client s3;
    @Autowired JdbcClient jdbc;
    @Autowired PlayerService players;

    final UUID ada = UUID.randomUUID();

    @BeforeEach
    void register() {
        MinioTestcontainersConfiguration.emptyBucket(s3);
        jdbc.sql("delete from media_asset").update();
        accounts.register(new AccountIdentifier(ada), new Email(ada + "@joutio.test"), null);
    }

    MvcTestResult upload(byte[] content, String declared) {
        return mvc.post().uri("/api/media").multipart().file(new MockMultipartFile("file", "image.png", "image/png", content))
                .param("rightsDeclared", declared).with(jwt().jwt(it -> it.subject(ada.toString()))).exchange();
    }

    @Test
    void anUploadAnswersCreatedWithTheImageAndItsAddress() {
        MvcTestResult answer = upload(Images.png(8, 6, Color.RED), "true");
        assertThat(answer).hasStatus(HttpStatus.CREATED).bodyJson().extractingPath("$.width").isEqualTo(8);
        assertThat(answer.getResponse().getHeader(HttpHeaders.LOCATION)).startsWith(MinioTestcontainersConfiguration.BASE_URL + "uploads/");
        assertThat(answer).bodyJson().extractingPath("$.id").asString().hasSize(36);
    }

    @Test
    void aMissingFileIsRefusedAfterTheRights() {
        MvcTestResult declared = mvc.post().uri("/api/media").multipart().param("rightsDeclared", "true")
                .with(jwt().jwt(it -> it.subject(ada.toString()))).exchange();
        assertThat(declared).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:media:fileMissing");
        assertThat(mvc.post().uri("/api/media").multipart().with(jwt().jwt(it -> it.subject(ada.toString()))).exchange())
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:media:rightsNotDeclared");
    }

    MvcTestResult send(HttpMethod method, String path, String body, Object... variables) {
        return mvc.method(method).uri(path, variables).with(jwt().jwt(it -> it.subject(ada.toString())))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    @Test
    void onlyOurImagesBecomeBannersAndPictograms() throws Exception {
        await().until(() -> players.find(new PlayerIdentifier(ada)).isPresent());
        String base = MinioTestcontainersConfiguration.BASE_URL;
        String uploaded = upload(Images.png(8, 6, Color.RED), "true").getResponse().getHeader(HttpHeaders.LOCATION);
        String topic = JsonPath.read(send(HttpMethod.POST, "/api/topics", "{\"names\":{},\"descriptions\":{},\"titles\":{},\"questions\":[],\"members\":[]}").getResponse().getContentAsString(), "$.topicId");
        assertThat(send(HttpMethod.PUT, "/api/topics/{id}/banner", "{\"url\":\"" + uploaded + "\"}", topic)).hasStatus(HttpStatus.NO_CONTENT);

        for (String foreign : List.of("https://ailleurs.test/pixel.png", base + "uploads/never-sent.jpg", base + "wikipedia/../../autre/x.png")) {
            assertRefused(send(HttpMethod.PUT, "/api/me/profile/banner", "{\"bannerUrl\":\"" + foreign + "\"}"));
            assertRefused(send(HttpMethod.PUT, "/api/topics/{id}/banner", "{\"url\":\"" + foreign + "\"}", topic));
            assertRefused(send(HttpMethod.PUT, "/api/topics/{id}/pictogram", "{\"url\":\"" + foreign + "\"}", topic));
        }
        for (String ours : List.of(uploaded, base + "wikipedia/a/ab/Seed.jpg", base + "pictogrammes/seed.svg")) {
            assertThat(send(HttpMethod.PUT, "/api/me/profile/banner", "{\"bannerUrl\":\"" + ours + "\"}")).hasStatus(HttpStatus.NO_CONTENT);
            assertThat(send(HttpMethod.PUT, "/api/topics/{id}/pictogram", "{\"url\":\"" + ours + "\"}", topic)).hasStatus(HttpStatus.NO_CONTENT);
        }
    }

    void assertRefused(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:media:unknownUrl");
    }

    @Test
    void theAdministrationIsForTheStaff() {
        assertThat(mvc.get().uri("/api/admin/media/stats").with(jwt().jwt(it -> it.subject(ada.toString()))).exchange())
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aShownImageIsDeletedOnlyWithForce() throws Exception {
        await().until(() -> players.find(new PlayerIdentifier(ada)).isPresent());
        accounts.grantStaff(new AccountIdentifier(ada));
        String url = upload(Images.png(7, 7, Color.RED), "true").getResponse().getHeader(HttpHeaders.LOCATION);
        send(HttpMethod.PUT, "/api/me/profile/banner", "{\"bannerUrl\":\"" + url + "\"}");
        String key = url.substring(MinioTestcontainersConfiguration.BASE_URL.length());
        var staff = jwt().jwt(it -> it.subject(ada.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));

        assertThat(mvc.delete().uri("/api/admin/media/objects?key={key}", key).with(staff).exchange()).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:media:referenced");
        assertThat(mvc.delete().uri("/api/admin/media/objects?key={key}&force=true", key).with(staff).exchange()).hasStatusOk();
        assertThat(MinioTestcontainersConfiguration.holds(s3, key)).isFalse();
    }

    @Test
    void theStaffPurgesAndDeletes() {
        upload(Images.png(9, 9, Color.BLUE), "true");
        accounts.grantStaff(new AccountIdentifier(ada));
        var staff = jwt().jwt(it -> it.subject(ada.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        assertThat(mvc.get().uri("/api/admin/media/stats").with(staff).exchange()).hasStatusOk()
                .bodyJson().extractingPath("$.assets.count").isEqualTo(1);
        assertThat(mvc.post().uri("/api/admin/media/purge-orphans").with(staff).exchange()).hasStatusOk();
        assertThat(mvc.delete().uri("/api/admin/media/objects?key=uploads/none.jpg").with(staff).exchange())
                .hasStatus(HttpStatus.NOT_FOUND);
    }
}
