/**
 * Prévenir un joueur : sa boîte de notifications, ses préférences et l'envoi sur ses téléphones.
 *
 * <p>Une notification naît d'un événement d'un autre module. Une catégorie coupée n'écrit rien. Seules les invitations, les appels
 * d'un joueur absent ou d'un adversaire qui attend, les messages d'un adversaire et les ajouts à l'équipe d'un sujet partent sur le téléphone, par Expo.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "player :: *", "topic :: *", "game :: *", "matchmaking :: *", "moderation :: *", "collection :: *", "chat :: *"})
package com.joutio.notification;
