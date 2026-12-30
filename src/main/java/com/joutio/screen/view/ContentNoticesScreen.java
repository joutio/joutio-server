package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import org.jspecify.annotations.Nullable;

/** Les contenus notifiés, de tout Joutio ou d'un {@code topic}. {@code waiting} : ceux qui attendent une décision, quelle que soit la page lue. */
public record ContentNoticesScreen(@Nullable TopicItem topic, long waiting, SearchResponse<ContentNoticeItem> notices) {}
