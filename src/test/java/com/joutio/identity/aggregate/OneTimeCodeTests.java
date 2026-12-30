package com.joutio.identity.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class OneTimeCodeTests {

    static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    final OneTimeCode code = new OneTimeCode(new Email("ada@joutio.test"), CodePurpose.SIGN_IN, "hash", NOW);

    @Test
    void aCodeLastsTenMinutes() {
        assertThat(code.usable(NOW.plus(Duration.ofMinutes(10)).minusMillis(1))).isTrue();
        assertThat(code.usable(NOW.plus(Duration.ofMinutes(10)))).isFalse();
    }

    @Test
    void aCodeAllowsFiveAttemptsAndARenewalForgetsThem() {
        IntStream.range(0, 4).forEach(i -> code.missed());
        assertThat(code.usable(NOW)).isTrue();
        assertThat(code.missed().usable(NOW)).isFalse();
        assertThat(code.renew("other", NOW).usable(NOW)).isTrue();
    }
}
