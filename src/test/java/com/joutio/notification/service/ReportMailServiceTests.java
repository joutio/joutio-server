package com.joutio.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.moderation.event.ContentNoticeReceived;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReported;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.service.ResendService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ReportMailServiceTests {

    @Autowired AccountService accounts;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;
    @MockitoBean ResendService mails;

    String staff;

    @BeforeEach
    void staffMember() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        staff = id.id() + "@joutio.test";
        accounts.register(id, new Email(staff), null);
        accounts.grantStaff(id);
    }

    @Test
    void theFirstOpenReportOfAPlayerIsMailedToTheStaff() {
        publish(reported(1));

        await().untilAsserted(() -> verify(mails).send(eq(staff), eq("Un joueur a été signalé"), contains("Ouvre Modération dans Joutio")));
    }

    @Test
    void theNextOpenReportsSendNothing() {
        publish(reported(2));
        awaitReactions();

        verify(mails, never()).send(eq(staff), anyString(), any());
    }

    /** L'adresse vient d'un formulaire public : elle ne devient jamais du HTML. */
    @Test
    void theAddressOfAReportedContentIsEscaped() {
        publish(new ContentNoticeReceived(new ContentNoticeIdentifier(UUID.randomUUID()), NoticeCategory.IMAGE_RIGHTS,
                "<a href=x>", Instant.now()));

        await().untilAsserted(() -> verify(mails).send(eq(staff), eq("Un contenu a été signalé comme illicite"),
                contains("&lt;a href=x&gt;")));
    }

    private static PlayerReported reported(int open) {
        return new PlayerReported(new ReportedPlayerIdentifier(UUID.randomUUID()), new PlayerReportIdentifier(UUID.randomUUID()),
                new PlayerIdentifier(UUID.randomUUID()), open, open, Instant.now(), 1);
    }

    private void publish(Object event) {
        transactions.executeWithoutResult(status -> events.publishEvent(event));
    }

    private void awaitReactions() {
        await().untilAsserted(() -> assertThat(jdbc.sql("select count(*) from event_publication where listener_id like '%ReportMailService%' and completion_date is null")
                .query(Long.class).single()).isZero());
    }
}
