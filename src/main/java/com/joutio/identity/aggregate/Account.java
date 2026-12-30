package com.joutio.identity.aggregate;

import com.joutio.identity.entity.Premium;
import com.joutio.identity.entity.Suspension;
import com.joutio.identity.event.AccountEvent.AccountBirthDateUpdated;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountPremiumExpired;
import com.joutio.identity.event.AccountEvent.AccountPremiumGranted;
import com.joutio.identity.event.AccountEvent.AccountPremiumRevoked;
import com.joutio.identity.event.AccountEvent.AccountRegistered;
import com.joutio.identity.event.AccountEvent.AccountReinstated;
import com.joutio.identity.event.AccountEvent.AccountStaffGranted;
import com.joutio.identity.event.AccountEvent.AccountStaffRevoked;
import com.joutio.identity.event.AccountEvent.AccountSignedOut;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.event.AccountEvent.AccountTermsAccepted;
import com.joutio.identity.event.AccountEvent.SocialProviderLinked;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.AccountStatus;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.ModerationNote;
import com.joutio.identity.valueobject.ModerationTerm;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.ReinstatementReason;
import com.joutio.identity.valueobject.RequiredAction;
import com.joutio.identity.valueobject.SocialProvider;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.identity.valueobject.TermsVersion;
import com.joutio.shared.exception.Problem;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/**
 * Un compte : se connecter, jouer, et ses droits. Le compte du système, qui joue les entraînements, ne se suspend pas et ne se
 * supprime pas. Un compte supprimé ne garde que son identifiant.
 */
@Getter
public class Account extends AbstractAggregateRoot<Account> implements AggregateRoot<Account, AccountIdentifier> {
    private static final int MIN_AGE = 15;
    private static final int MAX_AGE = 120;

    private final AccountIdentifier id;
    private final Instant createdAt;
    private @Nullable Email email;
    private @ElementCollection @Enumerated(EnumType.STRING) Set<SocialProvider> providers = EnumSet.noneOf(SocialProvider.class);
    private @Nullable LocalDate birthDate;
    private @Nullable TermsVersion termsVersion;
    private boolean staff;
    private @JoinColumn(name = "account_id", nullable = false) @OrderBy("since") List<Suspension> suspensions = new ArrayList<>();
    private @JoinColumn(name = "account_id", nullable = false) @OrderBy("grantedAt") List<Premium> premiums = new ArrayList<>();
    private @Nullable Instant deletedAt;
    private int openReports;
    private int totalReports;
    private @Nullable Instant lastReportedAt;
    /** La révision du dernier comptage de signalements reçu. */
    private long reportsRevision;
    private @Version Long version;

    public Account(AccountIdentifier id, Email email, @Nullable SocialProvider provider, Instant now) {
        this.id = id;
        this.email = email;
        this.createdAt = now;
        this.staff = id.equals(AccountIdentifier.SYSTEM);
        if (provider != null) {
            providers.add(provider);
        }
        registerEvent(new AccountRegistered(id));
    }

    public AccountStatus status(Instant now) {
        return deletedAt != null ? AccountStatus.DELETED : suspension(now).isPresent() ? AccountStatus.SUSPENDED : AccountStatus.ACTIVE;
    }

    public Optional<Suspension> suspension(Instant now) {
        return suspensions.stream().filter(it -> it.effective(now)).findFirst();
    }

    /** Le droit exercé : un compte suspendu n'en exerce aucun, même accordé. */
    public Optional<Premium> premium(Instant now) {
        return suspension(now).isPresent() ? Optional.empty() : premiums.stream().filter(it -> it.active(now)).findFirst();
    }

    /** Ce qu'il reste à donner avant d'entrer, dans l'ordre où l'app le demande. */
    public List<RequiredAction> missing(TermsVersion inForce) {
        List<RequiredAction> missing = new ArrayList<>();
        if (birthDate == null) {
            missing.add(RequiredAction.BIRTH_DATE);
        }
        if (!inForce.equals(termsVersion)) {
            missing.add(RequiredAction.TERMS);
        }
        return missing;
    }

    public Account link(SocialProvider provider) {
        requireNotDeleted();
        if (providers.add(provider)) {
            registerEvent(new SocialProviderLinked(id));
        }
        return this;
    }

    public Account grantStaff() {
        requireNotDeleted();
        if (!staff) {
            staff = true;
            registerEvent(new AccountStaffGranted(id));
        }
        return this;
    }

    public Account revokeStaff() {
        requireNotSystem();
        if (staff) {
            staff = false;
            registerEvent(new AccountStaffRevoked(id));
        }
        return this;
    }

    public Account suspend(SuspensionReason reason, @Nullable ModerationNote note, @Nullable ModerationTerm term, AccountIdentifier by, Instant now) {
        requireNotSystem();
        requireNotDeleted();
        requireNotSelf(by);
        if (suspension(now).isPresent()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:accountAlreadySuspended", "The account is already suspended");
        }
        Suspension suspension = new Suspension(reason, note, by, now, end(term, now));
        suspensions.add(suspension);
        registerEvent(new AccountSuspended(id, suspension.getId(), now));
        return this;
    }

    /**
     * Une décision met fin à la suspension en cours ; l'échéance ({@code EXPIRED}) enregistre, au nom du système, la fin d'une
     * suspension échue. Sans effet s'il n'y en a pas.
     */
    public Account reinstate(ReinstatementReason why, @Nullable ModerationNote note, AccountIdentifier by, Instant now) {
        boolean expiry = why == ReinstatementReason.EXPIRED;
        suspensions.stream().filter(it -> expiry ? it.overdue(now) : it.effective(now)).findFirst().ifPresent(suspension -> {
            suspension.reinstate(why, note, by, now);
            registerEvent(new AccountReinstated(id));
        });
        return this;
    }

    public Account grantPremium(PremiumSource source, @Nullable ModerationTerm term, AccountIdentifier by, Instant now) {
        requireNotSystem();
        requireNotDeleted();
        if (premiums.stream().anyMatch(it -> it.active(now))) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:premiumAlreadyActive",
                    "A premium right is already active: revoke it before granting another one");
        }
        premiums.add(new Premium(source, by, now, end(term, now)));
        registerEvent(new AccountPremiumGranted(id));
        return this;
    }

    public Account revokePremium(@Nullable ModerationNote note, AccountIdentifier by, Instant now) {
        premiums.stream().filter(it -> it.active(now)).findFirst().ifPresent(premium -> {
            premium.revoke(note, by, now);
            registerEvent(new AccountPremiumRevoked(id));
        });
        return this;
    }

    public Account expirePremium(Instant now) {
        premiums.stream().filter(it -> it.overdue(now)).findFirst().ifPresent(premium -> {
            premium.expire();
            registerEvent(new AccountPremiumExpired(id));
        });
        return this;
    }

    /** L'âge se juge au jour UTC : 15 ans révolus, 120 ans au plus. */
    public Account updateBirthDate(LocalDate date, Instant now) {
        requireNotSystem();
        requireNotDeleted();
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        if (date.isAfter(today) || date.plusYears(MAX_AGE + 1).compareTo(today) <= 0) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:invalidBirthDate", "This birth date is not valid");
        }
        if (date.plusYears(MIN_AGE).isAfter(today)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:underage", "Joutio is restricted to players aged 15 and over",
                    Map.of("minAge", MIN_AGE));
        }
        if (!date.equals(birthDate)) {
            birthDate = date;
            registerEvent(new AccountBirthDateUpdated(id));
        }
        return this;
    }

    public Account acceptTerms(TermsVersion accepted) {
        requireNotSystem();
        requireNotDeleted();
        if (!accepted.equals(termsVersion)) {
            termsVersion = accepted;
            registerEvent(new AccountTermsAccepted(id));
        }
        return this;
    }

    /** Un appareil se déconnecte. */
    public Account signOut() {
        registerEvent(new AccountSignedOut(id));
        return this;
    }

    /** Deux comptages peuvent arriver dans le désordre : le plus récent gagne. */
    public Account countReports(int open, int total, @Nullable Instant last, long revision) {
        if (deletedAt == null && revision > reportsRevision) {
            openReports = open;
            totalReports = total;
            lastReportedAt = last;
            reportsRevision = revision;
        }
        return this;
    }

    /** Un membre du staff efface le compte d'un joueur, jamais le sien ni celui d'un autre membre. */
    public Account deleteBy(AccountIdentifier by, Instant now) {
        requireNotSystem();
        requireNotSelf(by);
        if (staff) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:identity:staffAccountProtected", "A staff account cannot be deleted this way");
        }
        return delete(now);
    }

    public Account delete(Instant now) {
        requireNotSystem();
        if (deletedAt == null) {
            email = null;
            birthDate = null;
            termsVersion = null;
            staff = false;
            providers.clear();
            suspensions.clear();
            premiums.clear();
            openReports = 0;
            totalReports = 0;
            lastReportedAt = null;
            deletedAt = now;
            registerEvent(new AccountDeleted(id));
        }
        return this;
    }

    private static @Nullable Instant end(@Nullable ModerationTerm term, Instant now) {
        return term == null ? null : now.plus(term.duration());
    }

    private void requireNotSystem() {
        if (id.equals(AccountIdentifier.SYSTEM)) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:identity:systemAccountProtected", "The system account cannot be changed this way");
        }
    }

    private void requireNotSelf(AccountIdentifier by) {
        if (id.equals(by)) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:identity:ownAccountProtected", "This decision cannot be taken on one's own account");
        }
    }

    private void requireNotDeleted() {
        if (deletedAt != null) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:identity:userDeleted", "The account is deleted");
        }
    }
}
