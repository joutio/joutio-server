package com.joutio.screen.view;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Le Premium du joueur connecté, présent seulement quand il est effectif ; sans {@code until}, il n’a pas d’échéance. */
public record PremiumItem(@Nullable Instant until) {}
