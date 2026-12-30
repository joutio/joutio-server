package com.joutio.progression.valueobject;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DuelOutcome {
    WIN(1), DRAW(0.5), LOSS(0);

    /** Ce que l'issue vaut dans le calcul de l'Elo. */
    private final double elo;
}
