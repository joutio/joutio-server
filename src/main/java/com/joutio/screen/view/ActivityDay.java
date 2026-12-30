package com.joutio.screen.view;

import java.time.LocalDate;

/** Un jour joué et ses duels. */
public record ActivityDay(LocalDate date, int games) {}
