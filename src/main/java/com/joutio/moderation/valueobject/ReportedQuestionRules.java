package com.joutio.moderation.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Combien de signaleurs différents, et sur quelle durée, font suspendre une question. */
public record ReportedQuestionRules(int reporters, Duration window) implements ValueObject {

    public static final ReportedQuestionRules STANDARD = new ReportedQuestionRules(3, Duration.ofDays(7));

    public boolean suspends(long reporters) {
        return reporters >= this.reporters;
    }

    /** Les signalements plus anciens ne comptent plus, ni ceux d'avant la dernière remise à zéro de la question. */
    public Instant countedFrom(Instant questionCountedFrom, Instant now) {
        Instant start = now.minus(window);
        return start.isAfter(questionCountedFrom) ? start : questionCountedFrom;
    }
}
