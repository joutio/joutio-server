package com.joutio.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.joutio.identity.configuration.IdentityProperties;
import com.joutio.identity.repository.OneTimeCodes;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Le domaine des tests de charge, tel que la production le règle : deux variables, vides hors campagne. */
class OneTimeCodeServiceTests {

    static OneTimeCodeService service(String domain, String code) {
        var codes = new IdentityProperties.Codes(null, domain, code);
        var identity = new IdentityProperties(List.of(), "", Set.of(), "2026-11-15", null, codes, null);
        return new OneTimeCodeService(mock(OneTimeCodes.class), mock(PasswordEncoder.class), identity, Clock.systemUTC());
    }

    @Test
    void aReservedDomainWithoutACodeIsAnOrdinaryAddress() {
        assertThat(service("load.joutio.test", "").loadTest(new Email("lt-1@load.joutio.test"))).isFalse();
    }

    @Test
    void theReservedDomainIgnoresCase() {
        assertThat(service("Load.Joutio.test", "424242").loadTest(new Email("lt-1@load.joutio.test"))).isTrue();
    }
}
