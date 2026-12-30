package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import org.jspecify.annotations.Nullable;

/** Le titre porté et la page des titres débloqués. */
public record TitlesScreen(@Nullable EquippedTitleItem equipped, SearchResponse<TitleItem> titles) {}
