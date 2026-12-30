package com.joutio.identity.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** La version des conditions d'utilisation, par exemple {@code 2026-11-15}. */
public record TermsVersion(String termsVersion) implements ValueObject {

    public TermsVersion {
        termsVersion = termsVersion.trim();
        if (termsVersion.isEmpty() || termsVersion.length() > 32) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:invalidTermsVersion", "The terms version is empty or too long");
        }
    }
}
