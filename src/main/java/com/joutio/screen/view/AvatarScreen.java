package com.joutio.screen.view;

import java.util.List;

/** L'éditeur d'avatar : l'équipement du joueur et les cosmétiques qui ouvrent un style ou un trait, pour l'aide au déblocage. */
public record AvatarScreen(PlayerLoadout loadout, List<CosmeticItem> cosmetics) {}
