package com.joutio.identity.repository;

import com.joutio.identity.aggregate.SignIn;
import com.joutio.identity.identifier.SignInIdentifier;
import java.time.Instant;
import org.jmolecules.ddd.types.Repository;
import org.jmolecules.ddd.integration.AssociationResolver;

public interface SignIns extends Repository<SignIn, SignInIdentifier>, AssociationResolver<SignIn, SignInIdentifier> {

    SignIn save(SignIn signIn);

    void delete(SignIn signIn);

    void deleteByExpiresAtBefore(Instant now);
}
