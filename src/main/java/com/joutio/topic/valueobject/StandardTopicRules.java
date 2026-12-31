package com.joutio.topic.valueobject;

class StandardTopicRules implements TopicRules {

    private static final int PLAYABLE_QUESTIONS = 7;

    @Override
    public int playableQuestions() {
        return PLAYABLE_QUESTIONS;
    }

    @Override
    public boolean playable(long approvedQuestions) {
        return approvedQuestions >= PLAYABLE_QUESTIONS;
    }
}
