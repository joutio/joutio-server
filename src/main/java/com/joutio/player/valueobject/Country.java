package com.joutio.player.valueobject;

import com.joutio.shared.exception.Problem;
import java.util.Locale;
import java.util.Set;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** Un pays, par son code ISO 3166-1 à deux lettres, en majuscules. */
public record Country(String country) implements ValueObject {

    private static final Set<String> CODES = Set.of(Locale.getISOCountries());

    public Country {
        country = country.trim().toUpperCase(Locale.ROOT);
        if (!CODES.contains(country)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:invalidCountry", "The country must be an ISO 3166-1 alpha-2 code");
        }
    }
}
