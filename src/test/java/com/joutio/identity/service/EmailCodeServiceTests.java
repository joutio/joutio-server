package com.joutio.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import com.joutio.shared.exception.Problem;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest
class EmailCodeServiceTests {

    @Autowired EmailCodeService codes;
    @Autowired AccountService accounts;
    @Autowired JdbcClient jdbc;
    @MockitoBean MailService mails;

    Email ada;

    @BeforeEach
    void address() {
        ada = new Email(UUID.randomUUID() + "@joutio.test");
    }

    String received(Email to, CodePurpose purpose) {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mails, org.mockito.Mockito.atLeastOnce()).sendCode(eq(to), eq(purpose), code.capture());
        return code.getValue();
    }

    @Test
    void aCodeWorksOnceAndTheFirstOneCreatesTheAccount() {
        codes.requestSignIn(ada);
        String code = received(ada, CodePurpose.SIGN_IN);
        AccountIdentifier account = codes.signIn(ada, code);
        assertThat(accounts.find(account)).isPresent();
        assertThatThrownBy(() -> codes.signIn(ada, code)).isInstanceOf(Problem.class);
        codes.requestSignIn(ada);
        assertThat(codes.signIn(ada, received(ada, CodePurpose.SIGN_IN))).isEqualTo(account);
    }

    @Test
    void fiveSimultaneousWrongCodesExhaustTheCode() throws Exception {
        codes.requestSignIn(ada);
        String code = received(ada, CodePurpose.SIGN_IN);
        String wrong = code.equals("111111") ? "222222" : "111111";
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            pool.invokeAll(IntStream.range(0, 5).<Callable<Void>>mapToObj(i -> () -> {
                codes.signIn(ada, wrong);
                return null;
            }).toList());
        }
        while (jdbc.sql("select attempts from one_time_code where email = ?").param(ada.email()).query(Integer.class).single() < 5) {
            assertThatThrownBy(() -> codes.signIn(ada, wrong)).isInstanceOf(Problem.class);
        }
        assertThatThrownBy(() -> codes.signIn(ada, code)).isInstanceOf(Problem.class);
        codes.requestSignIn(ada);
        verify(mails, times(1)).sendCode(eq(ada), any(), any());
    }

    @Test
    void anotherCodeWaitsSixtySeconds() {
        codes.requestSignIn(ada);
        codes.requestSignIn(ada);
        verify(mails, times(1)).sendCode(eq(ada), any(), any());
        jdbc.sql("update one_time_code set sent_at = sent_at - interval '61 seconds' where email = ?").param(ada.email()).update();
        codes.requestSignIn(ada);
        verify(mails, times(2)).sendCode(eq(ada), any(), any());
    }

    /** La demande suivante, une minute plus tard. */
    void requestAfterAMinute(String sentAt) {
        jdbc.sql("update one_time_code set sent_at = " + sentAt + " where email = ?").param(ada.email()).update();
        codes.requestSignIn(ada);
    }

    @Test
    void anAddressReceivesTenSignInCodesADayEvenWhenTheyAreUsed() {
        codes.requestSignIn(ada);
        codes.signIn(ada, received(ada, CodePurpose.SIGN_IN));
        for (int i = 1; i <= 10; i++) {
            requestAfterAMinute("sent_at - interval '61 seconds'");
        }
        verify(mails, times(10)).sendCode(eq(ada), any(), any());
        assertThat(codes.signIn(ada, received(ada, CodePurpose.SIGN_IN))).isNotNull();

        requestAfterAMinute("sent_at - interval '1 day'");
        verify(mails, times(11)).sendCode(eq(ada), any(), any());
    }

    @Test
    void aCodeThatCouldNotBeSentCanBeAskedAgainAtOnce() {
        doThrow(new ResourceAccessException("down")).when(mails).sendCode(eq(ada), any(), any());
        codes.requestSignIn(ada);
        doNothing().when(mails).sendCode(eq(ada), any(), any());
        codes.requestSignIn(ada);
        assertThat(codes.signIn(ada, received(ada, CodePurpose.SIGN_IN))).isNotNull();
    }

    @Test
    void onlyTheReservedDomainHasAKnownCodeAndNoMail() {
        Email synthetic = new Email(UUID.randomUUID() + "@load.joutio.test");
        codes.requestSignIn(synthetic);
        verify(mails, never()).sendCode(eq(synthetic), any(), any());
        assertThat(codes.signIn(synthetic, "424242")).isNotNull();
        Email lookalike = new Email(UUID.randomUUID() + "@notload.joutio.test");
        codes.requestSignIn(lookalike);
        verify(mails).sendCode(eq(lookalike), any(), any());
    }

    @Test
    void theSystemAccountReceivesNoCode() {
        codes.requestSignIn(new Email("system@joutio.com"));
        verify(mails, never()).sendCode(eq(new Email("system@joutio.com")), any(), any());
    }

    @Test
    void anAccountIsDeletedWithItsOwnCodeOnly() {
        codes.requestSignIn(ada);
        String signIn = received(ada, CodePurpose.SIGN_IN);
        AccountIdentifier account = codes.signIn(ada, signIn);
        codes.requestDeletion(account);
        String deletion = received(ada, CodePurpose.ACCOUNT_DELETION);
        assertThatThrownBy(() -> codes.delete(account, deletion.equals("111111") ? "222222" : "111111")).isInstanceOf(Problem.class);
        assertThat(accounts.find(account)).isPresent();
        codes.delete(account, deletion);
        assertThat(accounts.find(account)).isEmpty();
        codes.requestSignIn(ada);
        assertThat(codes.signIn(ada, received(ada, CodePurpose.SIGN_IN))).isNotEqualTo(account);
    }
}
