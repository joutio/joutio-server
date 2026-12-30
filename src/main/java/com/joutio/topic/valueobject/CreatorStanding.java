package com.joutio.topic.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Où en est le créateur d'un sujet dans son plan. */
public record CreatorStanding(TopicPlan plan, long publishedTopics) implements ValueObject {

    /** Plus de sujets publiés que le plan gratuit n'en permet, sans Premium. */
    public boolean overQuota() {
        return plan == TopicPlan.FREE && publishedTopics > TopicPlan.FREE.getMaxPublishedTopics();
    }
}
