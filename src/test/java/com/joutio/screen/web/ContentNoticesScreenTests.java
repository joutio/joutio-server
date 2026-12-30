package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.service.ContentNoticeService;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import com.joutio.moderation.valueobject.NotifierQuality;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

/** Modération › Contenus, et ce que les écrans d'un sujet en disent au staff. */
class ContentNoticesScreenTests extends ScreenTestSupport {

    static final String NOTICES = "/api/admin/screens/content-notices";

    @Autowired ContentNoticeService notices;

    PlayerIdentifier staff;

    @BeforeEach
    void aStaffMember() {
        jdbc.sql("delete from content_notice").update();
        staff = player();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
    }

    @Test
    void theQueueIsPagedAndFollowsTheRequestedOrder() throws Exception {
        ContentNoticeIdentifier first = notice("https://exemple.com/a", null);
        ContentNoticeIdentifier second = notice("https://exemple.com/b", null);
        ContentNoticeIdentifier third = notice("https://exemple.com/c", null);
        receivedMinutesAgo(first, 2);
        receivedMinutesAgo(second, 1);

        JsonNode page = screen(staff, NOTICES + "?size=2");
        assertThat(shown(page)).containsExactly(id(third), id(second));
        assertThat(page.path("waiting").asInt()).isEqualTo(3);
        assertThat(page.path("notices").path("totalElements").asInt()).isEqualTo(3);
        assertThat(shown(screen(staff, NOTICES + "?size=2&page=1"))).containsExactly(id(first));
        assertThat(shown(screen(staff, NOTICES + "?sort=OLDEST"))).containsExactly(id(first), id(second), id(third));
    }

    @Test
    void aDecisionMovesTheNoticeAndLeavesNothingToDecide() throws Exception {
        PlayerIdentifier ana = player("Ana_92");
        ContentNoticeIdentifier notice = notice("https://exemple.com/a", ana);

        JsonNode waiting = screen(staff, NOTICES + "/{id}", notice.id());
        assertThat(waiting.path("actions").valueStream().map(JsonNode::asString)).containsExactly("DECIDE");
        assertThat(waiting.path("reporter").path("pseudonym").asString()).isEqualTo("Ana_92");
        assertThat(waiting.path("notifierEmail").asString()).isEqualTo("ana@example.test");
        assertThat(waiting.path("topic").isNull()).isTrue();

        notices.decide(notice, NoticeDecision.REJECTED, "Rien d'illicite", staff);

        JsonNode decided = screen(staff, NOTICES + "/{id}", notice.id());
        assertThat(decided.path("actions")).isEmpty();
        assertThat(decided.path("decisionReason").asString()).isEqualTo("Rien d'illicite");
        assertThat(shown(screen(staff, NOTICES))).isEmpty();
        JsonNode page = screen(staff, NOTICES + "?decided=true");
        assertThat(shown(page)).containsExactly(id(notice));
        assertThat(page.path("waiting").asInt()).isZero();
        assertThat(page.path("notices").path("content").get(0).path("decision").asString()).isEqualTo("REJECTED");
    }

    @Test
    void aTopicShowsItsOwnNotices() throws Exception {
        TopicIdentifier rome = topic("Rome");
        topic("Sparte");
        ContentNoticeIdentifier about = notice("https://go.joutio.com/t/" + rome.id(), null);
        notice("https://exemple.com/a", null);

        JsonNode page = screen(staff, NOTICES + "?topicId=" + rome.id());
        assertThat(shown(page)).containsExactly(id(about));
        assertThat(page.path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(page.path("waiting").asInt()).isOne();
        assertThat(screen(staff, "workshop/{id}", rome.id()).path("openNotices").asInt()).isOne();

        JsonNode reported = screen(staff, "/api/admin/screens/topics?reported=true");
        assertThat(reported.path("topics").path("totalElements").asInt()).isOne();
        assertThat(reported.path("topics").path("content").get(0).path("notices").asInt()).isOne();
        assertThat(reported.path("topics").path("content").get(0).path("todo").asInt()).isZero();
        assertThat(screen(staff, "/api/admin/screens/topics?reported=true&todo=true").path("topics").path("totalElements").asInt()).isZero();

        notices.decide(about, NoticeDecision.TOPIC_CLOSED, "Copie", staff);
        assertThat(screen(staff, "/api/admin/screens/topics?reported=true").path("topics").path("totalElements").asInt()).isZero();
        assertThat(screen(staff, "workshop/{id}", rome.id()).path("openNotices").asInt()).isZero();
    }

    @Test
    void aDeletedTopicLeavesTheAddress() throws Exception {
        String address = "https://go.joutio.com/t/" + UUID.randomUUID();
        JsonNode file = screen(staff, NOTICES + "/{id}", notice(address, null).id());

        assertThat(file.path("topic").isNull()).isTrue();
        assertThat(file.path("contentUrl").asString()).isEqualTo(address);
    }

    @Test
    void aPlayerReadsNoNotice() throws Exception {
        PlayerIdentifier ada = player();
        ContentNoticeIdentifier notice = notice("https://exemple.com/a", ada);

        assertThat(get(ada, NOTICES)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(ada, NOTICES + "/{id}", notice.id())).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(staff, NOTICES + "/{id}", UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
        TopicIdentifier hers = topic("Rome", "HISTORY", "PUBLISHED", ada.id(), 0, Instant.now());
        jdbc.sql("insert into topic_member (id, topic, player, role, added_at) values (gen_random_uuid(), ?, ?, 'CREATOR', now())").params(hers.id(), ada.id()).update();
        assertThat(screen(ada, "workshop/{id}", hers.id()).path("openNotices").isNull()).isTrue();
    }

    private ContentNoticeIdentifier notice(String address, @Nullable PlayerIdentifier reporter) {
        return notices.receive("Ana", "ana@example.test", NotifierQuality.RIGHTS_HOLDER, address, NoticeCategory.COPYRIGHT,
                "Cette image est la mienne, sans droit.", null, true, false, UUID.randomUUID().toString(), reporter);
    }

    private void receivedMinutesAgo(ContentNoticeIdentifier notice, int minutes) {
        jdbc.sql("update content_notice set received_at = received_at - make_interval(mins => ?) where id = ?").params(minutes, notice.id()).update();
    }

    private static String id(ContentNoticeIdentifier notice) {
        return notice.id().toString();
    }

    private static List<String> shown(JsonNode screen) {
        return screen.path("notices").path("content").valueStream().map(it -> it.path("noticeId").asString()).toList();
    }
}
