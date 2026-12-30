/** Comment deux joueurs se retrouvent : le défi, la recherche d'adversaire et le salon où la partie démarre. */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "player :: *", "presence :: *", "topic :: *", "game :: *", "progression :: *"})
package com.joutio.matchmaking;
