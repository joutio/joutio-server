package com.joutio.matchmaking.valueobject;

/**
 * Où est le joueur d'une partie rapide. {@code PRESENT} : dans l'app et libre, il peut être choisi. {@code BUSY} : un duel, un salon, une saisie.
 * {@code AWAY} : l'app est en arrière-plan ou délaissée ; il est prévenu quand un adversaire se présente.
 */
public enum Availability {PRESENT, BUSY, AWAY}
