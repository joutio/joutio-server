package com.joutio.topic.valueobject;

import java.time.Instant;

/** Sur quelle durée un sujet est « En ce moment », et combien de temps ses parties restent comptées. */
public interface TopicPlayRules {

    TopicPlayRules STANDARD = new StandardTopicPlayRules();

    Instant trendingFrom(Instant now);

    Instant forgottenBefore(Instant now);
}
