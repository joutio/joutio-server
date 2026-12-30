package com.joutio.topic.valueobject;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Les plafonds de création du créateur d'un sujet : brouillons, sujets publiés, questions par sujet. */
@Getter
@RequiredArgsConstructor
public enum TopicPlan {
    FREE(3, 1, 30), PREMIUM(20, 10, 150);

    private final int maxDraftTopics;
    private final int maxPublishedTopics;
    private final int maxQuestionsPerTopic;

    public static TopicPlan of(boolean premium) {
        return premium ? PREMIUM : FREE;
    }
}
