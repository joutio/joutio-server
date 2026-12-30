package com.joutio.identity.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SignInChannel;
import com.joutio.identity.valueobject.SignInStep;
import com.joutio.identity.valueobject.SocialProvider;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;

/** Se connecter avec l'adresse que Google ou Facebook garantit : le compte est créé, ou lié au fournisseur. */
@Service
@RequiredArgsConstructor
public class SocialSignInService {

    private final AccountService accounts;
    private final SignInService signIns;

    public SignInStep enter(Email email, SocialProvider provider, SignInChannel channel) {
        return signIns.start(accounts.enter(email, provider), channel);
    }

    /** Un outil ne demande ni date de naissance ni conditions. */
    public AccountIdentifier enterTool(Email email, SocialProvider provider) {
        AccountIdentifier account = accounts.enter(email, provider);
        signIns.admit(account);
        return account;
    }
}
