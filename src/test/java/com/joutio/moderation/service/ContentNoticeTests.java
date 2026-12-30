package com.joutio.moderation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.TestcontainersConfiguration;
import com.joutio.moderation.aggregate.ContentNotice;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import com.joutio.moderation.valueobject.NoticeStatus;
import com.joutio.moderation.valueobject.NotifierQuality;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES)
class ContentNoticeTests {

    @Autowired ContentNoticeService service;

    String address;
    final PlayerIdentifier staff = new PlayerIdentifier(UUID.randomUUID());

    /** Une adresse par test : la limite porte sur elle. */
    @BeforeEach
    void anotherAddress() {
        address = UUID.randomUUID().toString();
    }

    @Test
    void theTrapStoresNothing() {
        long before = service.received();
        ContentNoticeIdentifier id = receive("Ana", true, true);

        assertThat(id).isNotNull();
        assertThat(service.received()).isEqualTo(before);
    }

    @Test
    void goodFaithIsRequired() {
        assertRefused(() -> receive("Ana", false, false), "urn:joutio:notice:goodFaithRequired");
    }

    @Test
    void aBlankFieldIsRefused() {
        assertRefused(() -> receive(" ", true, false), "urn:joutio:notice:invalid");
    }

    @Test
    void theSixthNoticeOfTheHourIsRefused() {
        for (int i = 0; i < 5; i++) {
            receive("Ana", true, false);
        }
        assertRefused(() -> receive("Ana", true, false), "urn:joutio:notice:tooMany");
    }

    @Test
    void aDecisionCanBeChanged() {
        ContentNoticeIdentifier id = receive("Ana", true, false);
        assertThat(notice(id).getStatus()).isEqualTo(NoticeStatus.RECEIVED);
        long waiting = service.received();

        ContentNotice actioned = service.decide(id, NoticeDecision.IMAGE_REMOVED, "Image reproduite", staff);
        assertThat(actioned.getStatus()).isEqualTo(NoticeStatus.ACTIONED);
        assertThat(service.received()).isEqualTo(waiting - 1);

        service.decide(id, NoticeDecision.REJECTED, "Erreur", staff);

        ContentNotice rejected = notice(id);
        assertThat(rejected.getStatus()).isEqualTo(NoticeStatus.REJECTED);
        assertThat(rejected.getDecisionReason()).isEqualTo("Erreur");
        assertThat(rejected.getDecidedBy().getId()).isEqualTo(staff);
    }

    @Test
    void anUnknownNoticeIsNotFound() {
        assertRefused(() -> service.decide(new ContentNoticeIdentifier(UUID.randomUUID()), NoticeDecision.REJECTED, "?", staff),
                "urn:joutio:notice:notFound");
    }

    private ContentNotice notice(ContentNoticeIdentifier id) {
        return service.notice(id);
    }

    private ContentNoticeIdentifier receive(String name, boolean goodFaith, boolean trapped) {
        return service.receive(name, "ana@example.test", NotifierQuality.THIRD_PARTY, "https://joutio.com/x", NoticeCategory.COPYRIGHT,
                "Cette image est la mienne, sans droit.", null, goodFaith, trapped, address, null);
    }

    private static void assertRefused(Runnable action, String type) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(Problem.class,
                problem -> assertThat(problem.getBody().getType()).hasToString(type));
    }
}
