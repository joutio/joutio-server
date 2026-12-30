package com.joutio.progression.valueobject;

import java.time.LocalDate;
import org.jmolecules.ddd.types.ValueObject;

/** Un jour joué et ses duels. */
public record PlayedDay(LocalDate day, long games) implements ValueObject {}
