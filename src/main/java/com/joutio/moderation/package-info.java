/**
 * Ce qui se signale : une question, un joueur, un contenu illicite, un bug.
 *
 * <p>Une question ou un joueur signalé porte ses signalements : c'est ce qui se compte et se ferme. Un joueur n'a qu'un
 * signalement ouvert sur une même cible. Trois signaleurs différents d'une question la font suspendre, ce que fait
 * {@code topic}. L'équipe d'un sujet ne voit jamais qui a signalé.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "media :: *", "player :: *", "topic :: *", "game :: *"})
package com.joutio.moderation;
