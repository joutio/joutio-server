package com.joutio.screen.view;

import com.joutio.collection.valueobject.AvatarStyleState;

/** Un style et ce que le joueur peut en faire. */
public record AvatarStyleAccess(PlayerAvatar.Style style, AvatarStyleState state) {}
