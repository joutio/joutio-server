package com.joutio.screen.view;

import com.joutio.moderation.valueobject.PlayerReasonCount;
import com.joutio.shared.valueobject.SearchResponse;
import java.util.List;

/** Les signalements d'un joueur, ouverts ou clos. {@code total} et {@code reasons} les comptent tous, quel que soit le motif choisi. */
public record StaffPlayerReportsScreen(int total, List<PlayerReasonCount> reasons, SearchResponse<AdminUserReportItem> reports) {}
