package com.joutio.screen.view;

import java.time.LocalDate;
import java.util.List;

/** La Série : les jours joués de la fenêtre. */
public record StreakScreen(int currentStreak, int longestStreak, int totalActiveDays, LocalDate from, LocalDate to, List<ActivityDay> days) {}
