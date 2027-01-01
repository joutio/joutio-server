package com.joutio.screen.view;

/** Poussé à tous quand un joueur commence ou cesse d'attendre un adversaire : combien peuvent être choisis, le lecteur compris. */
public record SearchesSignal(int waitingPlayers) {}
