package com.joutio.topic.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Ce qu'il faut à un sujet pour se jouer : une question par manche, dans une même langue. */
public record TopicRules(int playableQuestions) implements ValueObject {

    public static final TopicRules STANDARD = new TopicRules(7);

    public boolean playable(long approvedQuestions) {
        return approvedQuestions >= playableQuestions;
    }
}
