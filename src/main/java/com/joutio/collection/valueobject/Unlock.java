package com.joutio.collection.valueobject;

import com.joutio.progression.valueobject.BadgeLevel;
import org.jmolecules.ddd.types.ValueObject;

/** Une façon de débloquer un cosmétique. */
public sealed interface Unlock {

    /** Offert à tous, sans rien faire : personne ne le possède. */
    record FreeUnlock() implements Unlock, ValueObject {}

    /** Atteindre ce palier de badge le donne, définitivement. */
    record BadgeUnlock(BadgeLevel level) implements Unlock, ValueObject {}

    /** Premium le prête, tant que dure l'abonnement. */
    record PremiumUnlock() implements Unlock, ValueObject {}
}
