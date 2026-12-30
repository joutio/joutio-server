package com.joutio.screen.view;

import java.util.List;

/** La recherche globale : les sujets publiés puis les joueurs trouvés. */
public record SearchScreen(List<TopicItem> topics, List<PlayerRowItem> players) {}
