package com.joutio.screen.view;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * L'Accueil : l'en-tête du joueur et les rails de sujets publiés.
 *
 * @param pseudonym absent tant que le profil n'est pas écrit
 * @param rating    Elo, absent avant le premier duel classé
 * @param streak    série de jours actifs en cours
 * @param trending  « En ce moment »
 * @param fresh     les derniers sujets publiés
 */
public record HomeScreen(@Nullable String pseudonym, boolean premium, @Nullable Integer rating, int streak, List<TopicItem> trending,
                         List<TopicItem> fresh) {}
