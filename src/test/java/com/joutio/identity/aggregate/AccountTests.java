package com.joutio.identity.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.AccountStatus;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.ModerationTerm;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.ReinstatementReason;
import com.joutio.identity.valueobject.SocialProvider;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.identity.valueobject.TermsVersion;
import com.joutio.shared.exception.Problem;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountTests {

    static final Instant NOW = Instant.parse("2026-11-13T10:00:00Z");
    static final Instant TOMORROW = NOW.plus(Duration.ofDays(1));

    final Account account = new Account(new AccountIdentifier(UUID.randomUUID()), new Email("Ada@Joutio.com "), SocialProvider.GOOGLE, NOW);

    static void refused(String type, org.assertj.core.api.ThrowableAssert.ThrowingCallable change) {
        assertThatThrownBy(change).isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:" + type));
    }

    static final ModerationTerm ONE_DAY = new ModerationTerm(Duration.ofDays(1));

    void suspend(ModerationTerm term) {
        account.suspend(SuspensionReason.SPAM, null, term, AccountIdentifier.SYSTEM, NOW);
    }

    @Test
    void aSuspensionEndsAtItsExactDateEvenIfNobodyRecordedIt() {
        suspend(ONE_DAY);
        assertThat(account.status(TOMORROW.minusMillis(1))).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(account.status(TOMORROW)).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void aSuspendedAccountIsNotSuspendedTwice() {
        suspend(null);
        refused("identity:accountAlreadySuspended", () -> suspend(ONE_DAY));
    }

    @Test
    void reinstatingTwiceChangesNothing() {
        suspend(null);
        account.reinstate(ReinstatementReason.MANUAL, null, AccountIdentifier.SYSTEM, TOMORROW);
        account.reinstate(ReinstatementReason.EXPIRED, null, AccountIdentifier.SYSTEM, TOMORROW.plusSeconds(1));
        assertThat(account.getSuspensions().getFirst().getReinstatementReason()).isEqualTo(ReinstatementReason.MANUAL);
    }

    @Test
    void reinstatingEndsTheSuspensionInForceAndNotAnOverdueOne() {
        suspend(ONE_DAY);
        account.suspend(SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM, TOMORROW);
        account.reinstate(ReinstatementReason.MANUAL, null, AccountIdentifier.SYSTEM, TOMORROW);
        assertThat(account.status(TOMORROW)).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void aLateExpiryNeverEndsASuspensionStillInForce() {
        suspend(null);
        account.reinstate(ReinstatementReason.EXPIRED, null, AccountIdentifier.SYSTEM, TOMORROW);
        assertThat(account.status(TOMORROW)).isEqualTo(AccountStatus.SUSPENDED);
    }

    @Test
    void theTermsVersionIsTrimmed() {
        assertThat(new TermsVersion(" 2026-11-15 ").termsVersion()).isEqualTo("2026-11-15");
    }

    @Test
    void aSuspendedAccountExercisesNoPremium() {
        account.grantPremium(PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM, NOW);
        suspend(ONE_DAY);
        assertThat(account.premium(NOW)).isEmpty();
        assertThat(account.premium(TOMORROW)).isPresent();
    }

    @Test
    void onlyOnePremiumIsActiveAtATime() {
        account.grantPremium(PremiumSource.MANUAL, ONE_DAY, AccountIdentifier.SYSTEM, NOW);
        refused("identity:premiumAlreadyActive", () -> account.grantPremium(PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM, NOW));
        account.grantPremium(PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM, TOMORROW);
        assertThat(account.getPremiums()).hasSize(2);
    }

    @Test
    void aTermLastsFromOneHourToTenYears() {
        refused("moderation:termInvalid", () -> new ModerationTerm(Duration.ofMinutes(59)));
        refused("moderation:termInvalid", () -> new ModerationTerm(Duration.ofDays(3651)));
    }

    @Test
    void joutioStartsAtFifteenOnTheDayItself() {
        account.updateBirthDate(LocalDate.of(2011, 11, 13), NOW);
        refused("identity:underage", () -> account.updateBirthDate(LocalDate.of(2011, 11, 14), NOW));
    }

    @Test
    void aBirthDateIsNeitherInTheFutureNorOlderThanOneHundredAndTwentyYears() {
        account.updateBirthDate(LocalDate.of(1905, 11, 14), NOW);
        refused("identity:invalidBirthDate", () -> account.updateBirthDate(LocalDate.of(1905, 11, 13), NOW));
        refused("identity:invalidBirthDate", () -> account.updateBirthDate(LocalDate.of(2026, 11, 14), NOW));
    }

    @Test
    void aDeletedAccountKeepsNothingAndAcceptsNothing() {
        account.delete(NOW);
        account.delete(TOMORROW);
        assertThat(account.getDeletedAt()).isEqualTo(NOW);
        assertThat(account.getEmail()).isNull();
        assertThat(account.getProviders()).isEmpty();
        refused("identity:userDeleted", () -> suspend(null));
    }

    @Test
    void theStaffDeletesAPlayerButNeitherThemselvesNorAColleague() {
        AccountIdentifier by = new AccountIdentifier(UUID.randomUUID());
        refused("identity:ownAccountProtected", () -> account.deleteBy(account.getId(), NOW));
        refused("identity:ownAccountProtected", () -> account.suspend(SuspensionReason.SPAM, null, null, account.getId(), NOW));
        account.grantStaff();
        refused("identity:staffAccountProtected", () -> account.deleteBy(by, NOW));
        account.revokeStaff();
        account.deleteBy(by, NOW);
        assertThat(account.getDeletedAt()).isEqualTo(NOW);
    }

    @Test
    void theSystemAccountIsProtected() {
        Account system = new Account(AccountIdentifier.SYSTEM, new Email("system@joutio.com"), null, NOW);
        assertThat(system.isStaff()).isTrue();
        refused("identity:systemAccountProtected", () -> system.delete(NOW));
        refused("identity:systemAccountProtected", system::revokeStaff);
        refused("identity:systemAccountProtected", () -> system.suspend(SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM, NOW));
    }

    @Test
    void anOlderCountIsIgnored() {
        account.countReports(2, 3, NOW, 5);
        account.countReports(1, 1, NOW.minusSeconds(60), 4);

        assertThat(account.getOpenReports()).isEqualTo(2);
        assertThat(account.getTotalReports()).isEqualTo(3);
        assertThat(account.getLastReportedAt()).isEqualTo(NOW);
    }
}
