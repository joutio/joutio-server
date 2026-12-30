package com.joutio.identity.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.aggregate.SignIn;
import com.joutio.identity.configuration.IdentityProperties;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SignInIdentifier;
import com.joutio.identity.repository.SignIns;
import com.joutio.identity.valueobject.RequiredAction;
import com.joutio.identity.valueobject.SignInChannel;
import com.joutio.identity.valueobject.SignInStep;
import com.joutio.identity.valueobject.TermsVersion;
import com.joutio.shared.exception.Problem;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.moments.DayHasPassed;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** Une connexion, de l'adresse prouvée à l'entrée : tout de suite, ou après la date de naissance et les conditions. */
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class SignInService {

    private final SignIns signIns;
    private final AccountService accounts;
    private final IdentityProperties identity;
    private final Clock clock;

    public SignInStep start(AccountIdentifier id, SignInChannel channel) {
        Account account = admitted(id);
        List<RequiredAction> missing = missing(account);
        return missing.isEmpty() ? granted(account) : waiting(account, signIns.save(new SignIn(id, channel, clock.instant())), missing);
    }

    public SignInStep current(SignInIdentifier id, SignInChannel channel) {
        return next(open(id, channel));
    }

    public SignInStep giveBirthDate(SignInIdentifier id, SignInChannel channel, LocalDate birthDate) {
        SignIn signIn = open(id, channel);
        accounts.updateBirthDate(signIn.getAccount().getId(), birthDate);
        return next(signIn);
    }

    public SignInStep acceptTerms(SignInIdentifier id, SignInChannel channel, TermsVersion version) {
        SignIn signIn = open(id, channel);
        if (!version.equals(inForce())) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:termsVersionOutdated", "Newer terms are in force",
                    Map.of("termsVersion", identity.termsVersion()));
        }
        accounts.acceptTerms(signIn.getAccount().getId(), version);
        return next(signIn);
    }

    /** Refuse un compte qui ne peut pas entrer, sans rien lui demander de plus : la connexion des outils. */
    @Transactional(readOnly = true)
    public void admit(AccountIdentifier id) {
        admitted(id);
    }

    /** Ce qui empêche d'émettre un jeton, renouvellement compris : refus, ou actions à faire. */
    @Transactional(readOnly = true)
    public List<RequiredAction> missing(AccountIdentifier id) {
        return missing(admitted(id));
    }

    @DomainEventHandler
    void on(DayHasPassed day) {
        signIns.deleteByExpiresAtBefore(clock.instant());
    }

    private SignInStep next(SignIn signIn) {
        Account account = admitted(signIn.getAccount().getId());
        List<RequiredAction> missing = missing(account);
        if (missing.isEmpty()) {
            signIns.delete(signIn);
            return granted(account);
        }
        return waiting(account, signIn, missing);
    }

    private SignIn open(SignInIdentifier id, SignInChannel channel) {
        return signIns.findById(id).filter(it -> it.open(channel, clock.instant())).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:identity:signInNotFound", "This sign-in has expired or does not exist"));
    }

    private List<RequiredAction> missing(Account account) {
        return account.missing(inForce());
    }

    private TermsVersion inForce() {
        return new TermsVersion(identity.termsVersion());
    }

    /** Le compte du système joue et signe, mais personne ne se connecte avec. */
    private Account admitted(AccountIdentifier id) {
        Account account = accounts.find(id).filter(it -> !id.equals(AccountIdentifier.SYSTEM)).orElseThrow(() ->
                new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:userDeleted", "This account no longer exists"));
        account.suspension(clock.instant()).ifPresent(suspension -> {
            Problem refusal = new Problem(HttpStatus.FORBIDDEN, "urn:joutio:identity:accountSuspended", "This account is suspended");
            refusal.getBody().setProperty("suspendedUntil", suspension.getUntil());
            refusal.getBody().setProperty("suspensionReason", suspension.getReason());
            throw refusal;
        });
        return account;
    }

    private static SignInStep granted(Account account) {
        return new SignInStep(account.getId(), account.getEmail(), null, List.of(), null);
    }

    private SignInStep waiting(Account account, SignIn signIn, List<RequiredAction> missing) {
        return new SignInStep(account.getId(), account.getEmail(), signIn.getId(), missing, missing.contains(RequiredAction.TERMS) ? inForce() : null);
    }
}
