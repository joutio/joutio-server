/**
 * Le compte : se connecter (code par e-mail, Google, Facebook ; les joueurs et les outils d'exploitation), et le droit de jouer.
 *
 * <p>Un compte tient les compteurs des signalements qui le visent, pour le staff ; les signalements sont à {@code moderation}.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *"})
package com.joutio.identity;
