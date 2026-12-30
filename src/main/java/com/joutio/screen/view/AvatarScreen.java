package com.joutio.screen.view;

import java.util.List;

/** L'éditeur d'avatar : le casier du joueur et les articles qui ouvrent un style, pour l'aide au déblocage. */
public record AvatarScreen(PlayerLocker locker, List<ArticleItem> articles) {}
