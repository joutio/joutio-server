package com.joutio.identity.aggregate;

import com.joutio.identity.identifier.OneTimeCodeIdentifier;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.OneTimeCodeRules;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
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
        return !spent && OneTimeCodeRules.STANDARD.usable(sentAt, attempts, now);
    }

    public boolean tooSoonForAnother(Instant now) {
        return !spent && OneTimeCodeRules.STANDARD.tooSoonForAnother(sentAt, now);
    }

    public boolean dailyLimitReached(Instant now) {
        return sentOn(now) && OneTimeCodeRules.STANDARD.dailyLimitReached(purpose, sentThatDay);
    }

    private boolean sentOn(Instant now) {
        return LocalDate.ofInstant(sentAt, ZoneOffset.UTC).equals(LocalDate.ofInstant(now, ZoneOffset.UTC));
    }
}
