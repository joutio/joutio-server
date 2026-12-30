package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.valueobject.Bio;
import com.joutio.screen.configuration.ShareProperties;
import com.joutio.screen.view.SharePage;
import com.joutio.topic.identifier.TopicIdentifier;
import java.io.UnsupportedEncodingException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Les liens go.joutio.com, ouverts sans jeton. */
class ShareLinkTests extends PlayersScreenTestSupport {

    private static final String GENERIC = "<title>Joutio</title>";

    @Autowired RoomService rooms;
    @Autowired ShareProperties share;

    @Test
    void aShareLinkNeedsNoToken() throws Exception {
        String pseudonym = unique("Nadia");
        PlayerIdentifier nadia = player(pseudonym);
        players.updateBio(nadia, new Bio("Quiz addict"));
        jdbc.sql("update player set banner_url = 'https://media.joutio.test/banner.webp' where id = ?").param(nadia.id()).update();

        MvcTestResult result = open("/go/p/" + nadia.id());

        assertThat(result).hasStatusOk();
        assertThat(result.getResponse().getContentType()).isEqualTo("text/html;charset=UTF-8");
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=300, public");
        assertThat(html(result))
                .contains("<title>" + pseudonym + " te défie sur Joutio</title>")
                .contains("<meta name=\"description\" content=\"Quiz addict\">")
                .contains("<meta property=\"og:image\" content=\"https://media.joutio.test/banner.webp\">")
                .contains("https://go.joutio.com/p/" + nadia.id())
                .contains("https://app.joutio.com/players/" + nadia.id())
                .contains("intent://go.joutio.com/p/" + nadia.id() + "#Intent;scheme=https;package=com.joutio.app");
    }

    @Test
    void aPseudonymIsEscaped() throws Exception {
        PlayerIdentifier me = player();
        players.updateBio(me, new Bio("<script>alert(1)</script>"));
        assertThat(html(open("/go/p/" + me.id())))
                .contains("content=\"&lt;script&gt;alert(1)&lt;/script&gt;\"")
                .doesNotContain("<script>alert");

        // Le domaine refuse ces caractères dans un pseudonyme : la page les échappe quand même.
        SharePage page = new SharePage("<b>\"Eve\"</b> te défie sur Joutio", "Rejoins <Eve>", "https://joutio.com/og.png", "/players/u1");
        assertThat(new SharePageRenderer(share).render(page, "/p/u1"))
                .contains("<meta property=\"og:title\" content=\"&lt;b&gt;&quot;Eve&quot;&lt;/b&gt; te défie sur Joutio\">")
                .contains("<p>Rejoins &lt;Eve&gt;</p>")
                .doesNotContain("<b>");
    }

    @Test
    void aHiddenPlayerGivesTheGenericPage() throws Exception {
        PlayerIdentifier suspended = player(unique("Sam"));
        accounts.suspend(new AccountIdentifier(suspended.id()), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        PlayerIdentifier deleted = player(unique("Gone"));
        accounts.delete(new AccountIdentifier(deleted.id()));

        for (String id : new String[] {suspended.id().toString(), deleted.id().toString(), UUID.randomUUID().toString(), "unknown_id-1"}) {
            assertThat(html(open("/go/p/" + id))).as(id).contains(GENERIC).contains("https://app.joutio.com/\"")
                    .contains("https://joutio.com/og.png");
        }
    }

    @Test
    void anExpiredSuspensionShowsThePlayerAgain() throws Exception {
        String pseudonym = unique("Lea");
        PlayerIdentifier lea = player(pseudonym);
        accounts.suspend(new AccountIdentifier(lea.id()), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        jdbc.sql("update suspension set until = ? where account_id = ?")
                .params(Instant.now().minusSeconds(1).atOffset(ZoneOffset.UTC), lea.id()).update();

        assertThat(html(open("/go/p/" + lea.id()))).contains(pseudonym + " te défie sur Joutio");
    }

    @Test
    void aPublishedTopicShowsItsNameDescriptionAndBanner() throws Exception {
        TopicIdentifier rome = topic("Rome <antique>");
        jdbc.sql("insert into topic_descriptions (topic_id, language, description) values (?, 'FR', 'Les Césars')").param(rome.id()).update();
        jdbc.sql("update topic set banner_url = 'https://media.joutio.test/rome.webp' where id = ?").param(rome.id()).update();

        assertThat(html(open("/go/t/" + rome.id())))
                .contains("<title>Rome &lt;antique&gt; sur Joutio : viens me défier !</title>")
                .contains("content=\"Les Césars\"")
                .contains("https://media.joutio.test/rome.webp")
                .contains("https://app.joutio.com/topics/" + rome.id());
    }

    @Test
    void anUnpublishedTopicGivesTheGenericPage() throws Exception {
        TopicIdentifier draft = topic("Secret", "HISTORY", "DRAFT", UUID.randomUUID(), 0, Instant.now());

        for (String id : new String[] {draft.id().toString(), UUID.randomUUID().toString(), "nope"}) {
            MvcTestResult result = open("/go/t/" + id);
            assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=300, public");
            assertThat(html(result)).as(id).contains(GENERIC).contains("https://app.joutio.com/topics\"").doesNotContain("Secret");
        }
    }

    @Test
    void aWaitingRoomInvitesToJoinAndIsNeverCached() throws Exception {
        RoomIdentifier room = rooms.share(player(), topic("Rome"));

        MvcTestResult result = open("/go/j/" + room.id());

        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-cache");
        assertThat(html(result)).contains("Un défi t&#39;attend sur Joutio").contains("https://app.joutio.com/join/" + room.id());
    }

    @Test
    void aClosedRoomSaysSo() throws Exception {
        PlayerIdentifier ada = player();
        RoomIdentifier cancelled = rooms.share(ada, topic("Rome"));
        rooms.cancel(cancelled, ada);

        for (String id : new String[] {cancelled.id().toString(), UUID.randomUUID().toString(), "nope"}) {
            assertThat(html(open("/go/j/" + id))).as(id).contains("<title>Salon expiré ou introuvable</title>");
        }
    }

    @Test
    void aMalformedIdentifierIsNotFound() {
        for (String uri : new String[] {"/go/p/a.b", "/go/t/a%3Cb", "/go/j/" + "a".repeat(65)}) {
            assertThat(open(uri)).as(uri).hasStatus(HttpStatus.NOT_FOUND);
        }
    }

    @Test
    void theAppsAreDeclaredForTheLinks() {
        MvcTestResult apple = open("/.well-known/apple-app-site-association");
        assertThat(apple.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=3600");
        assertThat(apple).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"applinks":{"details":[{"appIDs":[],"components":[{"/":"/p/*"},{"/":"/t/*"},{"/":"/j/*"}]}]}}
                """);
        MvcTestResult android = open("/.well-known/assetlinks.json");
        assertThat(android.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=3600");
        assertThat(android).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"relation":["delegate_permission/common.handle_all_urls"],
                  "target":{"namespace":"android_app","package_name":"com.joutio.app","sha256_cert_fingerprints":[]}}]
                """);
    }

    private MvcTestResult open(String uri) {
        return mvc.get().uri(java.net.URI.create(uri)).exchange();
    }

    private static String html(MvcTestResult result) throws UnsupportedEncodingException {
        assertThat(result).hasStatusOk();
        return result.getResponse().getContentAsString();
    }
}
