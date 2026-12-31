/**
 * Ce que deux joueurs se disent autour d'une partie : un seul fil, du salon au résultat.
 *
 * <p>Il naît au premier message. Le salon terminé est vite effacé : le fil retient alors la partie, ou disparaît avec lui s'il n'y
 * en a pas eu.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "player :: *", "game :: *", "collection :: *", "matchmaking :: *"})
package com.joutio.chat;
