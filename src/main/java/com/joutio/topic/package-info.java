/**
 * Les sujets et leurs questions.
 *
 * <p>Une question est proposée par un membre de l'équipe, puis approuvée ou rejetée par un gestionnaire ; une question
 * rejetée se corrige et repart. Approuvée, elle se joue jusqu'à sa suspension, son archivage ou sa suppression. En attente,
 * approuvée ou suspendue, elle occupe une place du plafond du sujet. Un sujet publié qui n'a plus de quoi jouer après une
 * suspension, un archivage ou une suppression repasse en brouillon.
 *
 * <p>Une question tient le nombre de ses signalements ouverts. Trop signalée, approuvée, elle est suspendue, sauf si elle a été
 * réactivée ou restaurée depuis le dernier signalement compté. Compter et juger les signalements est à {@code moderation}.
 *
 * <p>Un sujet a une équipe : son créateur, des administrateurs et des rédacteurs. Le créateur et les administrateurs Premium le
 * gèrent ; ajouter un membre demande Premium, comme nommer un administrateur. Un créateur publie un sujet en gratuit, dix en
 * Premium. Un créateur gratuit qui en a publié davantage voit ses sujets publiés gelés, jusqu'à dépublier ou repasser Premium.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "media :: *", "player :: *"})
package com.joutio.topic;
