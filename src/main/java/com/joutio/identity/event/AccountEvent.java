package com.joutio.identity.event;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SuspensionIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à un compte. */
public sealed interface AccountEvent extends DomainEvent {

    AccountIdentifier account();

    record AccountRegistered(AccountIdentifier account) implements AccountEvent {}

    record SocialProviderLinked(AccountIdentifier account) implements AccountEvent {}

    record AccountSuspended(AccountIdentifier account, SuspensionIdentifier suspension, Instant suspendedAt) implements AccountEvent {}

    record AccountReinstated(AccountIdentifier account) implements AccountEvent {}

    record AccountPremiumGranted(AccountIdentifier account) implements AccountEvent {}

    record AccountPremiumRevoked(AccountIdentifier account) implements AccountEvent {}

    record AccountPremiumExpired(AccountIdentifier account) implements AccountEvent {}

    record AccountStaffGranted(AccountIdentifier account) implements AccountEvent {}

    record AccountStaffRevoked(AccountIdentifier account) implements AccountEvent {}

    record AccountBirthDateUpdated(AccountIdentifier account) implements AccountEvent {}

    record AccountTermsAccepted(AccountIdentifier account) implements AccountEvent {}

    record AccountSignedOut(AccountIdentifier account) implements AccountEvent {}

    record AccountDeleted(AccountIdentifier account) implements AccountEvent {}
}
