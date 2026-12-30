package com.joutio.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.ReinstatementReason;
import com.joutio.identity.valueobject.SuspensionReason;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpServerErrorException;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest
class MailServiceTests {

    static final List<String> SENT = new CopyOnWriteArrayList<>();
    static HttpServer resend;
    static volatile int status = 200;

    @Autowired AccountService accounts;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;

    @Autowired MailService mails;

    static void start(int port) throws IOException {
        resend = HttpServer.create(new InetSocketAddress(port), 0);
        resend.createContext("/emails", call -> {
            SENT.add(call.getRequestHeaders().getFirst("Authorization") + " " + new String(call.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            call.sendResponseHeaders(status, -1);
            call.close();
        });
        resend.start();
    }

    @DynamicPropertySource
    static void fakeResend(DynamicPropertyRegistry properties) throws IOException {
        start(0);
        properties.add("joutio.mail.api-key", () -> "key");
        properties.add("joutio.mail.base-url", () -> "http://localhost:" + resend.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        resend.stop(0);
    }

    @Test
    void aSuspendedPlayerLearnsWhyAndUntilWhen() {
        AccountIdentifier ada = new AccountIdentifier(UUID.randomUUID());
        accounts.register(ada, new Email(ada.id() + "@joutio.test"), null);
        accounts.suspend(ada, SuspensionReason.CHEATING, null, null, AccountIdentifier.SYSTEM);
        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> SENT.stream().anyMatch(it -> it.contains(ada.id().toString())));
        assertThat(SENT).filteredOn(it -> it.contains(ada.id().toString())).singleElement().asString().startsWith("Bearer key").contains(ada.id() + "@joutio.test", "définitivement", "triche");
    }

    /** Resend ferme les connexions laissées ouvertes : l'envoi suivant ne doit pas partir sur une connexion morte. */
    @Test
    void aConnectionClosedByTheMailServerIsNotReused() throws IOException {
        Email to = new Email(UUID.randomUUID() + "@joutio.test");
        mails.sendCode(to, CodePurpose.SIGN_IN, "111111");
        int port = resend.getAddress().getPort();
        resend.stop(0);
        start(port);
        mails.sendCode(to, CodePurpose.SIGN_IN, "222222");
        assertThat(SENT).filteredOn(it -> it.contains(to.email())).hasSize(2);
    }

    /** Un refus de Resend remonte tel quel : le client HTTP ne renvoie pas l'e-mail de lui-même. */
    @Test
    void anOverloadedMailServerIsAskedOnce() {
        Email to = new Email(UUID.randomUUID() + "@joutio.test");
        status = 503;
        try {
            assertThatThrownBy(() -> mails.sendCode(to, CodePurpose.SIGN_IN, "333333")).isInstanceOf(HttpServerErrorException.class);
        } finally {
            status = 200;
        }
        assertThat(SENT).filteredOn(it -> it.contains(to.email())).hasSize(1);
    }

    @Test
    void aLiftedSuspensionSendsNothing() {
        AccountIdentifier bob = new AccountIdentifier(UUID.randomUUID());
        accounts.register(bob, new Email(bob.id() + "@joutio.test"), null);
        transactions.executeWithoutResult(it -> {
            accounts.suspend(bob, SuspensionReason.CHEATING, null, null, AccountIdentifier.SYSTEM);
            accounts.reinstate(bob, ReinstatementReason.MANUAL, null, AccountIdentifier.SYSTEM);
        });
        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> jdbc
                .sql("select count(*) from event_publication where listener_id like '%MailService%' and completion_date is null").query(Long.class).single() == 0);
        assertThat(SENT).noneMatch(it -> it.contains(bob.id().toString()));
    }
}
