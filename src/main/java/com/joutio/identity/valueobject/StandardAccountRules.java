package com.joutio.identity.valueobject;

import com.joutio.identity.problem.AccountProblem.InvalidBirthDate;
import com.joutio.identity.problem.AccountProblem.Underage;
import java.time.LocalDate;

class StandardAccountRules implements AccountRules {

    private static final int MIN_AGE = 15;
    private static final int MAX_AGE = 120;

    @Override
    public void requireAge(LocalDate birthDate, LocalDate today) {
        if (birthDate.isAfter(today) || !birthDate.plusYears(MAX_AGE + 1L).isAfter(today)) {
            throw new InvalidBirthDate();
        }
        if (birthDate.plusYears(MIN_AGE).isAfter(today)) {
            throw new Underage(MIN_AGE);
        }
    }
}
