package com.joutio.identity.valueobject;

import com.joutio.identity.problem.AccountProblem.InvalidBirthDate;
import com.joutio.identity.problem.AccountProblem.Underage;
import java.time.LocalDate;
import org.jmolecules.ddd.types.ValueObject;

/** L'âge pour jouer. */
public record AccountRules(int minAge, int maxAge) implements ValueObject {

    public static final AccountRules STANDARD = new AccountRules(15, 120);

    public void requireAge(LocalDate birthDate, LocalDate today) {
        if (birthDate.isAfter(today) || !birthDate.plusYears(maxAge + 1L).isAfter(today)) {
            throw new InvalidBirthDate();
        }
        if (birthDate.plusYears(minAge).isAfter(today)) {
            throw new Underage(minAge);
        }
    }
}
