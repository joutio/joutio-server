package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Un signalement et la carte de son auteur, absente d'un compte supprimé. */
public record AdminUserReportItem(UserReport report, @Nullable PlayerCard reporter) {}
