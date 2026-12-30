package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Un endroit où une image est affichée : chez un joueur pour une bannière de profil, sinon dans un sujet. */
public record StaffMediaPlace(StaffMediaUse use, @Nullable PlayerCard player, @Nullable TopicItem topic) {}
