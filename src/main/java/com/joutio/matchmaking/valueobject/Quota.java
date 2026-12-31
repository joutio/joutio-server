package com.joutio.matchmaking.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Combien un joueur peut en avoir d'ouverts à la fois, selon son plan. */
public record Quota(int free, int premium) implements ValueObject {

    public static final Quota UNLIMITED = new Quota(Integer.MAX_VALUE, Integer.MAX_VALUE);

    public int limit(boolean premium) {
        return premium ? this.premium : free;
    }

    public boolean reached(long open, boolean premium) {
        return open >= limit(premium);
    }
}
