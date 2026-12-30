package com.joutio.screen.view;

import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un titre du sujet, débloqué ou non ; sans titre saisi, le client compose « palier · sujet ». */
public record TopicTitleItem(TitleTier tier, @Nullable String title, int xpThreshold, @Nullable Instant unlockedAt, boolean worn) {}
