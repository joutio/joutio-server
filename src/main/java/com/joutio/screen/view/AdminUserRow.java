package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Un compte et la carte de son joueur, absente sans profil. */
public record AdminUserRow(AdminUser account, @Nullable PlayerCard player) {}
