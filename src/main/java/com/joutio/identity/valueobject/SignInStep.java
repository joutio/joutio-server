package com.joutio.identity.valueobject;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SignInIdentifier;
import java.util.List;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Où en est une connexion : accordée quand il ne reste rien à donner. La version des conditions n'est là que s'il faut les accepter. */
public record SignInStep(AccountIdentifier account, Email email, @Nullable SignInIdentifier signIn, List<RequiredAction> actions,
                         @Nullable TermsVersion termsVersion) implements ValueObject {

    public boolean granted() {
        return actions.isEmpty();
    }
}
