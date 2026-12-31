package com.joutio.topic.valueobject;

class StandardQuestionRules implements QuestionRules {

    private static final int ENOUGH_ANSWERS = 10;

    @Override
    public boolean judgeable(int answers) {
        return answers >= ENOUGH_ANSWERS;
    }
}
