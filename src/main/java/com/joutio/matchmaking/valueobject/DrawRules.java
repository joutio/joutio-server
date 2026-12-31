package com.joutio.matchmaking.valueobject;

import com.joutio.topic.valueobject.Difficulty;

/** La difficulté visée par le tirage des questions, d'après l'XP des joueurs sur le sujet. */
public interface DrawRules {

    DrawRules STANDARD = new StandardDrawRules();

    Difficulty difficulty(long xp);

    /** Aucun des deux n'a encore joué ce sujet. */
    Difficulty unknown();
}
