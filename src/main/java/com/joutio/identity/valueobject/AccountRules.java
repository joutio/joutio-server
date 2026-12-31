package com.joutio.identity.valueobject;

import java.time.LocalDate;

/** L'âge pour jouer. */
public interface AccountRules {

    AccountRules STANDARD = new StandardAccountRules();

    void requireAge(LocalDate birthDate, LocalDate today);
}
