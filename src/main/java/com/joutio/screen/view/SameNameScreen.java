package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Nom d'un sujet : le sujet publié qui porte déjà ce nom. */
public record SameNameScreen(@Nullable TopicItem sameName) {}
