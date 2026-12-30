package com.joutio.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SignInIdentifier;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SignInChannel;
import com.joutio.identity.valueobject.SignInStep;
import com.joutio.shared.exception.Problem;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest
class SignInServiceTests {

    @Autowired SignInService signIns;
    @Autowired AccountService accounts;
    @Autowired JdbcClient jdbc;

    AccountIdentifier ada;

    @BeforeEach
    void newAccount() {
        ada = new AccountIdentifier(UUID.randomUUID());
        accounts.register(ada, new Email(ada.id() + "@joutio.test"), null);
    }

    static void refused(String type, ThrowingCallable request) {
        assertThatThrownBy(request).isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:" + type));
    }

    @Test
    void anExpiredSignInIsNotFound() {
        SignInIdentifier signIn = signIns.start(ada, SignInChannel.WEB).signIn();
        assertThat(signIns.current(signIn, SignInChannel.WEB).granted()).isFalse();
        jdbc.sql("update sign_in set expires_at = expires_at - interval '15 minutes' where id = ?").param(signIn.id()).update();
        refused("identity:signInNotFound", () -> signIns.current(signIn, SignInChannel.WEB));
    }

    @Test
    void theSystemAccountNeverSignsIn() {
        refused("identity:userDeleted", () -> signIns.start(AccountIdentifier.SYSTEM, SignInChannel.WEB));
        refused("identity:userDeleted", () -> signIns.missing(AccountIdentifier.SYSTEM));
    }

    @Test
    void aDeletedAccountNeverSignsIn() {
        accounts.delete(ada);
        refused("identity:userDeleted", () -> signIns.start(ada, SignInChannel.MOBILE));
    }

    @Test
    void theSameActionSentTwiceAtOnceSucceedsTwice() throws Exception {
        for (int round = 0; round < 5; round++) {
            newAccount();
            SignInIdentifier signIn = signIns.start(ada, SignInChannel.MOBILE).signIn();
            try (var devices = Executors.newVirtualThreadPerTaskExecutor()) {
                for (Future<SignInStep> answer : devices.invokeAll(IntStream.range(0, 2)
                        .<Callable<SignInStep>>mapToObj(i -> () -> signIns.giveBirthDate(signIn, SignInChannel.MOBILE, LocalDate.of(1990, 6, 15)))
                        .toList())) {
                    assertThat(answer.get().actions()).hasSize(1);
                }
            }
        }
    }
}
