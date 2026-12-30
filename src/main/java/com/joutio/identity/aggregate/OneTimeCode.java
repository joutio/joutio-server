package com.joutio.identity.aggregate;

import com.joutio.identity.identifier.OneTimeCodeIdentifier;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.springframework.data.domain.AbstractAggregateRoot;

/**
 * Un code envoyé par e-mail : un seul par adresse et par usage, valable dix minutes et cinq essais, une seule fois. Une adresse reçoit
 * au plus dix codes de connexion par jour UTC.
 */
@Getter
public class OneTimeCode extends AbstractAggregateRoot<OneTimeCode> implements AggregateRoot<OneTimeCode, OneTimeCodeIdentifier> {

    private static final Duration LIFETIME = Duration.ofMinutes(10);
    private static final Duration BEFORE_ANOTHER = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_SIGN_IN_CODES_PER_DAY = 10;

    private final OneTimeCodeIdentifier id;
    private final Email email;
    private final @Enumerated(EnumType.STRING) CodePurpose purpose;
    private String hash;
    private int attempts;
    private Instant sentAt;
    /** Les codes envoyés le jour de {@code sentAt}. */
    private int sentThatDay;
    /** Utilisé, ou jamais parti : un autre peut être demandé tout de suite, le compte du jour reste. */
    private boolean spent;
    private @Version Long version;

    public OneTimeCode(Email email, CodePurpose purpose, String hash, Instant now) {
        this.id = new OneTimeCodeIdentifier(UUID.randomUUID());
        this.email = email;
        this.purpose = purpose;
        this.hash = hash;
        this.sentAt = now;
        this.sentThatDay = 1;
    }

    public OneTimeCode renew(String hash, Instant now) {
        this.sentThatDay = sentOn(now) ? sentThatDay + 1 : 1;
        this.hash = hash;
        this.attempts = 0;
        this.spent = false;
        this.sentAt = now;
        return this;
    }

    public OneTimeCode missed() {
        attempts++;
        return this;
    }

    public OneTimeCode redeemed() {
        spent = true;
        return this;
    }

    /** L'e-mail n'est pas parti : il ne compte pas. */
    public OneTimeCode notSent() {
        spent = true;
        sentThatDay--;
        return this;
    }

    public boolean usable(Instant now) {
        return !spent && attempts < MAX_ATTEMPTS && now.isBefore(sentAt.plus(LIFETIME));
    }

    public boolean tooSoonForAnother(Instant now) {
        return !spent && now.isBefore(sentAt.plus(BEFORE_ANOTHER));
    }

    public boolean dailyLimitReached(Instant now) {
        return purpose == CodePurpose.SIGN_IN && sentThatDay >= MAX_SIGN_IN_CODES_PER_DAY && sentOn(now);
    }

    private boolean sentOn(Instant now) {
        return LocalDate.ofInstant(sentAt, ZoneOffset.UTC).equals(LocalDate.ofInstant(now, ZoneOffset.UTC));
    }
}
