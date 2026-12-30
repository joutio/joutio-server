/** Ce qu'un joueur gagne en jouant (XP, Elo, séries, badges, titres), les classements d'un sujet, et ce qu'il porte : avatar et titre. */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "player :: *", "topic :: *", "game :: *"})
package com.joutio.progression;
