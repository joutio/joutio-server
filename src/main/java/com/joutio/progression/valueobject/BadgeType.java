package com.joutio.progression.valueobject;

/** Comment un {@link Badge} s'acquiert : palier après palier sur un compteur, ou d'un coup. */
public enum BadgeType {

    /** Une échelle de paliers, chacun à sa cible. */
    LADDER,

    /** Un exploit ponctuel, sans progression. */
    FEAT
}
