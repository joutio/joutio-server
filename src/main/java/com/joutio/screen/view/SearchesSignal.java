package com.joutio.screen.view;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Poussé à tous quand une recherche commence ou se termine : jusqu'à quand quelqu'un cherche, {@code null} si personne. */
public record SearchesSignal(@Nullable Instant searchingUntil) {}
