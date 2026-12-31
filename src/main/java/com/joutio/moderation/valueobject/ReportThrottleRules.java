package com.joutio.moderation.valueobject;

import java.time.Instant;

/** Combien d'envois d'un même formulaire un expéditeur peut faire. */
public interface ReportThrottleRules {

    ReportThrottleRules STANDARD = new StandardReportThrottleRules();

    boolean admits(int alreadySent);

    Instant countedFrom(Instant now);
}
