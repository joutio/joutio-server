package com.joutio.identity.aggregate;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SignInIdentifier;
import com.joutio.identity.valueobject.SignInChannel;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Une connexion en attente : le joueur a prouvé son adresse, il lui reste sa date de naissance ou les conditions. Valable quinze minutes, sur le même canal. */
@Getter
public class SignIn extends AbstractAggregateRoot<SignIn> implements AggregateRoot<SignIn, SignInIdentifier> {

    private static final Duration LIFETIME = Duration.ofMinutes(15);

    private final SignInIdentifier id;
    private final Association<Account, AccountIdentifier> account;
    private final @Enumerated(EnumType.STRING) SignInChannel channel;
    private final Instant expiresAt;

    public SignIn(AccountIdentifier account, SignInChannel channel, Instant now) {
        this.id = new SignInIdentifier(UUID.randomUUID());
        this.account = Association.forId(account);
        this.channel = channel;
        this.expiresAt = now.plus(LIFETIME);
    }

    public boolean open(SignInChannel channel, Instant now) {
        return this.channel == channel && now.isBefore(expiresAt);
    }
}
