package com.joutio.identity.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Ce que permet un code envoyé par e-mail : sa durée, ses essais, et combien une adresse en reçoit. */
public record OneTimeCodeRules(Duration validity, Duration beforeAnother, int attempts, int signInCodesPerDay) implements ValueObject {

    public static final OneTimeCodeRules STANDARD = new OneTimeCodeRules(Duration.ofMinutes(10), Duration.ofSeconds(60), 5, 10);

    public boolean usable(Instant sentAt, int attempts, Instant now) {
        return attempts < this.attempts && now.isBefore(sentAt.plus(validity));
    }

    public boolean tooSoonForAnother(Instant sentAt, Instant now) {
        return now.isBefore(sentAt.plus(beforeAnother));
    }

    /** Seuls les codes de connexion ont un plafond par jour. */
    public boolean dailyLimitReached(CodePurpose purpose, int sentThatDay) {
        return purpose == CodePurpose.SIGN_IN && sentThatDay >= signInCodesPerDay;
    }
}
