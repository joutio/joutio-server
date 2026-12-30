package com.joutio.identity.service;

import com.joutio.identity.aggregate.Account;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.event.AccountEvent.AccountPremiumExpired;
import com.joutio.identity.event.AccountEvent.AccountReinstated;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.ModerationTerm;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.SuspensionReason;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.TestPropertySource;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest
@TestPropertySource(properties = "joutio.identity.admin-emails=boss@joutio.test,lead@joutio.test,Chief@Joutio.test")
class AccountServiceTests {

    @Autowired AccountService accounts;
    @Autowired AccountTermService terms;

    @Autowired JdbcClient jdbc;

    static final ModerationTerm ONE_DAY = new ModerationTerm(Duration.ofDays(1));

    AccountIdentifier ada;

    @BeforeEach
    void newAccount() {
        ada = new AccountIdentifier(UUID.randomUUID());
        accounts.register(ada, new Email(ada.id() + "@joutio.test"), null);
    }

    @Test
    void theSystemAccountExistsFromTheStart() {
        assertThat(accounts.find(AccountIdentifier.SYSTEM)).get().extracting(Account::isStaff).isEqualTo(true);
    }

    @Test
    void anAddressBelongsToOneAccount() {
        assertThatThrownBy(() -> accounts.register(new AccountIdentifier(UUID.randomUUID()), new Email(ada.id() + "@JOUTIO.test"), null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anOverdueSuspensionIsRecordedAsOver(Scenario scenario) {
        accounts.suspend(ada, SuspensionReason.SPAM, null, ONE_DAY, AccountIdentifier.SYSTEM);
        aDayPasses("suspension");
        scenario.stimulate(this::theNextMinute).andWaitForEventOfType(AccountReinstated.class).matching(it -> it.account().equals(ada)).toArrive();
    }

    @Test
    void anOverduePremiumIsRecordedAsOver(Scenario scenario) {
        accounts.grantPremium(ada, PremiumSource.MANUAL, ONE_DAY, AccountIdentifier.SYSTEM);
        aDayPasses("premium");
        scenario.stimulate(this::theNextMinute).andWaitForEventOfType(AccountPremiumExpired.class).matching(it -> it.account().equals(ada)).toArrive();
        assertThat(accounts.premium(ada)).isFalse();
    }

    @Test
    void anAdministratorAddressIsBornStaff() {
        AccountIdentifier boss = accounts.enter(new Email("Boss@joutio.test"), null);
        assertThat(accounts.find(boss).orElseThrow().isStaff()).isTrue();
        assertThat(accounts.find(ada).orElseThrow().isStaff()).isFalse();
        accounts.revokeStaff(boss);
        assertThat(accounts.enter(new Email("boss@joutio.test"), null)).isEqualTo(boss);
        assertThat(accounts.find(boss).orElseThrow().isStaff()).isFalse();
    }

    @Test
    void aListedAccountBecomesStaffAtStartup() {
        AccountIdentifier lead = accounts.enter(new Email("lead@joutio.test"), null);
        accounts.revokeStaff(lead);

        restart();

        assertThat(staff(lead)).isTrue();
        assertThat(staff(ada)).isFalse();
    }

    @Test
    void anUnlistedAccountLosesStaffAtStartup() {
        accounts.grantStaff(ada);

        restart();

        assertThat(staff(ada)).isFalse();
    }

    @Test
    void theSystemAccountStaysStaffAtStartup() {
        restart();

        assertThat(staff(AccountIdentifier.SYSTEM)).isTrue();
    }

    @Test
    void theListIgnoresCase() {
        AccountIdentifier chief = accounts.enter(new Email("chief@joutio.test"), null);
        assertThat(staff(chief)).isTrue();

        restart();

        assertThat(staff(chief)).isTrue();
    }

    @Test
    void aDeletedAccountIsNoLongerFound() {
        accounts.delete(ada);
        assertThat(accounts.find(ada)).isEmpty();
    }

    /** Ce que fait un redémarrage, sans relancer l'application. */
    private void restart() {
        accounts.on(mock(ApplicationStartedEvent.class));
    }

    private boolean staff(AccountIdentifier id) {
        return accounts.find(id).orElseThrow().isStaff();
    }

    /** Avance l'échéance plutôt que l'horloge ; hors du stimulus, dont la transaction la cacherait à la tâche qui la lit. */
    private void aDayPasses(String table) {
        jdbc.sql("update " + table + " set until = until - interval '1 day' where account_id = ?").param(ada.id()).update();
    }

    private void theNextMinute() {
        terms.on(MinuteHasPassed.of(LocalDateTime.now()));
    }
}
