package com.joutio.identity.valueobject;

import com.joutio.identity.problem.AccountProblem.InvalidTermsVersion;
import org.jmolecules.ddd.types.ValueObject;

/** La version des conditions d'utilisation, par exemple {@code 2026-11-15}. */
public record TermsVersion(String termsVersion) implements ValueObject {

    public TermsVersion {
        termsVersion = termsVersion.trim();
        if (termsVersion.isEmpty() || termsVersion.length() > 32) {
            throw new InvalidTermsVersion();
        }
    }
}
