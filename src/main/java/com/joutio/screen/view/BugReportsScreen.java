package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;

/** Les bugs signalés. {@code waiting} : ceux qui restent à traiter, quelle que soit la page lue. */
public record BugReportsScreen(long waiting, SearchResponse<BugReportItem> bugs) {}
