package com.joutio.player.valueobject;

import com.joutio.player.problem.PlayerProblem.InvalidCountry;
import java.util.Locale;
import java.util.Set;
import org.jmolecules.ddd.types.ValueObject;

/** Un pays, par son code ISO 3166-1 à deux lettres, en majuscules. */
public record Country(String country) implements ValueObject {

    private static final Set<String> CODES = Set.of(Locale.getISOCountries());

    public Country {
        country = country.trim().toUpperCase(Locale.ROOT);
        if (!CODES.contains(country)) {
            throw new InvalidCountry();
        }
    }
}
