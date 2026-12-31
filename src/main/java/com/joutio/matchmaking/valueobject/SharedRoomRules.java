package com.joutio.matchmaking.valueobject;

/** Un salon ouvert par un lien : le seul qu'un joueur ouvre sans adversaire, donc plafonné. */
class SharedRoomRules extends StandardRoomRules {

    @Override
    public Quota quota() {
        return new Quota(5, 20);
    }
}
