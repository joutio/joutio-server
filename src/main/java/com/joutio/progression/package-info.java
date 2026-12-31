/** Ce qu'un joueur a accompli en jouant : son Elo, ses compteurs, ses badges, sa maîtrise et ses titres, et les classements d'un sujet. */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "player :: *", "topic :: *", "game :: *"})
package com.joutio.progression;
