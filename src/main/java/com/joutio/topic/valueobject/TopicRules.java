package com.joutio.topic.valueobject;

/** Ce qu'il faut à un sujet pour se jouer : une question par manche, dans une même langue. */
public interface TopicRules {

    TopicRules STANDARD = new StandardTopicRules();

    int playableQuestions();

    boolean playable(long approvedQuestions);
}
