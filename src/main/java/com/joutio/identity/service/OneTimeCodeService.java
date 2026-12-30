package com.joutio.identity.service;

import com.joutio.identity.aggregate.OneTimeCode;
import com.joutio.identity.configuration.IdentityProperties;
import com.joutio.identity.repository.OneTimeCodes;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.modulith.moments.DayHasPassed;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
class OneTimeCodeService {

    private final OneTimeCodes codes;
    private final PasswordEncoder hashes;
    private final IdentityProperties identity;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    /** Le code à envoyer ; vide si l'on vient d'en envoyer un, ou si l'adresse a reçu tous ceux du jour. Les tests de charge n'envoient rien. */
    Optional<String> issue(Email email, CodePurpose purpose) {
        Instant now = clock.instant();
        Optional<OneTimeCode> last = codes.findByEmailAndPurpose(email, purpose);
        if (last.filter(it -> it.tooSoonForAnother(now) || it.dailyLimitReached(now) && !loadTest(email)).isPresent()) {
            return Optional.empty();
        }
        String code = purpose == CodePurpose.SIGN_IN ? signInCode(email) : randomCode();
        String hash = hashes.encode(code);
        codes.save(last.map(it -> it.renew(hash, now)).orElseGet(() -> new OneTimeCode(email, purpose, hash, now)));
        return Optional.of(code);
    }

    /** Vrai une seule fois. Un essai manqué est compté : il ne lève donc pas d'exception ici, elle annulerait le décompte. */
    boolean redeem(Email email, CodePurpose purpose, String code) {
        Optional<OneTimeCode> sent = codes.findByEmailAndPurpose(email, purpose).filter(it -> it.usable(clock.instant()));
        if (sent.isEmpty()) {
            return false;
        }
        if (!hashes.matches(code, sent.get().getHash())) {
            codes.save(sent.get().missed());
            return false;
        }
        if (purpose == CodePurpose.SIGN_IN) {
            codes.save(sent.get().redeemed());
        } else {
            codes.delete(sent.get());
        }
        return true;
    }

    /** L'e-mail n'est pas parti : le joueur peut en redemander un tout de suite. */
    void forget(Email email, CodePurpose purpose) {
        codes.findByEmailAndPurpose(email, purpose).ifPresent(code -> codes.save(code.notSent()));
    }

    @DomainEventHandler
    void on(DayHasPassed day) {
        Instant now = clock.instant();
        // Les envois du jour restent comptés, et les codes de la veille encore valables restent.
        Instant today = now.truncatedTo(ChronoUnit.DAYS);
        Instant anHourAgo = now.minus(Duration.ofHours(1));
        codes.deleteBySentAtBefore(today.isBefore(anHourAgo) ? today : anHourAgo);
    }

    private String signInCode(Email email) {
        IdentityProperties.Codes settings = identity.codes();
        if (loadTest(email)) {
            return settings.loadTestCode();
        }
        return settings.fixed() != null ? settings.fixed() : randomCode();
    }

    boolean loadTest(Email email) {
        String domain = identity.codes().loadTestDomain();
        String code = identity.codes().loadTestCode();
        return domain != null && !domain.isBlank() && code != null && !code.isBlank()
                && email.email().endsWith("@" + domain.trim().toLowerCase(Locale.ROOT));
    }

    private String randomCode() {
        return "%06d".formatted(random.nextInt(1_000_000));
    }
}
