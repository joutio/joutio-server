package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import java.util.List;

/** Mes sujets ; `tiers` : les paliers qu'un nouveau sujet pourra nommer, avant même d'exister. */
public record WorkshopScreen(CreationQuotaItem quota, List<WorkshopTopicItem> todo, SearchResponse<WorkshopTopicItem> topics,
                             List<WorkshopTopicScreen.TierItem> tiers) {}
