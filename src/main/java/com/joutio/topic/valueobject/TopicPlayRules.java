package com.joutio.topic.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Sur quelle durée un sujet est « En ce moment », et combien de temps ses parties restent comptées. */
public record TopicPlayRules(Duration trending, Duration kept) implements ValueObject {

    public static final TopicPlayRules STANDARD = new TopicPlayRules(Duration.ofHours(24), Duration.ofDays(2));

    public Instant trendingFrom(Instant now) {
        return now.minus(trending);
    }

    public Instant forgottenBefore(Instant now) {
        return now.minus(kept);
    }
}
