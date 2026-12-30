package com.joutio.identity.repository;

import com.joutio.identity.aggregate.OneTimeCode;
import com.joutio.identity.identifier.OneTimeCodeIdentifier;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import java.time.Instant;
import java.util.Optional;
import org.jmolecules.ddd.types.Repository;

public interface OneTimeCodes extends Repository<OneTimeCode, OneTimeCodeIdentifier> {

    OneTimeCode save(OneTimeCode code);

    void delete(OneTimeCode code);

    Optional<OneTimeCode> findByEmailAndPurpose(Email email, CodePurpose purpose);

    void deleteBySentAtBefore(Instant limit);
}
