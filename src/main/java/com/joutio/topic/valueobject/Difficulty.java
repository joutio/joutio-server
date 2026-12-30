package com.joutio.topic.valueobject;

public enum Difficulty {
    EASY, MEDIUM, HARD, EXPERT;

    /** D'après le pourcentage de bonnes réponses. */
    public static Difficulty of(double success) {
        return success >= 80 ? EASY : success >= 60 ? MEDIUM : success >= 40 ? HARD : EXPERT;
    }
}
