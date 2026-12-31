package com.joutio.identity.valueobject;

import java.time.Instant;

/** Ce que permet un code envoyé par e-mail : sa durée, ses essais, et combien une adresse en reçoit. */
public interface OneTimeCodeRules {

    OneTimeCodeRules STANDARD = new StandardOneTimeCodeRules();

    boolean usable(Instant sentAt, int attempts, Instant now);

    boolean tooSoonForAnother(Instant sentAt, Instant now);

    /** Seuls les codes de connexion ont un plafond par jour. */
    boolean dailyLimitReached(CodePurpose purpose, int sentThatDay);
}
