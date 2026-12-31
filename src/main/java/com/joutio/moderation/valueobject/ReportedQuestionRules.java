package com.joutio.moderation.valueobject;

import java.time.Instant;

/** Combien de signaleurs différents, et sur quelle durée, font suspendre une question. */
public interface ReportedQuestionRules {

    ReportedQuestionRules STANDARD = new StandardReportedQuestionRules();

    boolean suspends(long reporters);

    /** Les signalements plus anciens ne comptent plus, ni ceux d'avant la dernière remise à zéro de la question. */
    Instant countedFrom(Instant questionCountedFrom, Instant now);
}
