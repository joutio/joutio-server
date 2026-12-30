package com.joutio.identity.service;

import com.joutio.identity.aggregate.Account;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.Map;
import java.util.Collection;
import com.joutio.identity.configuration.IdentityProperties;
import com.joutio.identity.entity.Suspension;
import com.joutio.identity.event.AccountReportsCounted;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.modulith.events.ApplicationModuleListener;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.repository.Accounts;
import com.joutio.identity.valueobject.AccountFilter;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.ModerationNote;
import com.joutio.identity.valueobject.ModerationTerm;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.ReinstatementReason;
import com.joutio.identity.valueobject.SocialProvider;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.identity.valueobject.TermsVersion;
import com.joutio.shared.exception.Problem;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class AccountService {

    private final Accounts accounts;
    private final IdentityProperties identity;
    private final Clock clock;

    /** Le compte de cette adresse, créé à la première connexion. */
    public AccountIdentifier enter(Email email, @Nullable SocialProvider provider) {
        Optional<Account> known = accounts.findByEmail(email);
        if (known.isEmpty()) {
            AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
            register(id, email, provider);
            return id;
        }
        AccountIdentifier id = known.get().getId();
        if (provider != null) {
            link(id, provider);
        }
        return id;
    }

    /** Le compte d'une adresse d'administrateur naît staff ; ensuite, la liste est relue à chaque démarrage. */
    public void register(AccountIdentifier id, Email email, @Nullable SocialProvider provider) {
        Account account = new Account(id, email, provider, clock.instant());
        accounts.save(identity.adminEmails().contains(email) ? account.grantStaff() : account);
    }

    public void link(AccountIdentifier id, SocialProvider provider) {
        change(id, account -> account.link(provider));
    }

    public void suspend(AccountIdentifier id, SuspensionReason reason, @Nullable ModerationNote note, @Nullable ModerationTerm term, AccountIdentifier by) {
        change(id, account -> account.suspend(reason, note, term, by, clock.instant()));
    }

    public void reinstate(AccountIdentifier id, ReinstatementReason reason, @Nullable ModerationNote note, AccountIdentifier by) {
        change(id, account -> account.reinstate(reason, note, by, clock.instant()));
    }

    public void grantPremium(AccountIdentifier id, PremiumSource source, @Nullable ModerationTerm term, AccountIdentifier by) {
        change(id, account -> account.grantPremium(source, term, by, clock.instant()));
    }

    public void revokePremium(AccountIdentifier id, @Nullable ModerationNote note, AccountIdentifier by) {
        change(id, account -> account.revokePremium(note, by, clock.instant()));
    }

    public void grantStaff(AccountIdentifier id) {
        change(id, Account::grantStaff);
    }

    public void revokeStaff(AccountIdentifier id) {
        change(id, Account::revokeStaff);
    }

    public void updateBirthDate(AccountIdentifier id, LocalDate birthDate) {
        change(id, account -> account.updateBirthDate(birthDate, clock.instant()));
    }

    public void acceptTerms(AccountIdentifier id, TermsVersion version) {
        change(id, account -> account.acceptTerms(version));
    }

    void signOut(AccountIdentifier id) {
        find(id).ifPresent(account -> accounts.save(account.signOut()));
    }

    public void delete(AccountIdentifier id) {
        change(id, account -> account.delete(clock.instant()));
    }

    public void deleteBy(AccountIdentifier id, AccountIdentifier by) {
        change(id, account -> account.deleteBy(by, clock.instant()));
    }

    void expirePremium(AccountIdentifier id) {
        change(id, account -> account.expirePremium(clock.instant()));
    }

    /** Un compte supprimé n'existe plus pour personne. */
    @Transactional(readOnly = true)
    public Optional<Account> find(AccountIdentifier id) {
        return accounts.findById(id).filter(account -> account.getDeletedAt() == null);
    }

    /** Les comptes de ces identifiants, les comptes supprimés exceptés. */
    @Transactional(readOnly = true)
    public Map<AccountIdentifier, Account> byId(Collection<AccountIdentifier> ids) {
        return accounts.findByIdIn(ids).stream().filter(account -> account.getDeletedAt() == null)
                .collect(Collectors.toMap(Account::getId, Function.identity()));
    }

    /** Les personnes qui administrent Joutio : le compte du système n'en est pas une. */
    @Transactional(readOnly = true)
    public List<AccountIdentifier> staff() {
        return accounts.findByStaffIsTrueAndDeletedAtIsNull().stream().map(Account::getId).filter(id -> !id.equals(AccountIdentifier.SYSTEM)).toList();
    }

    /** Le compte, supprimé ou non. */
    @Transactional(readOnly = true)
    public Optional<Account> findAny(AccountIdentifier id) {
        return accounts.findById(id);
    }

    /** Les comptes que ce filtre retient. */
    @Transactional(readOnly = true)
    public Page<Account> search(AccountFilter filter, Pageable page) {
        return accounts.findAll(filter.of(clock.instant()), page);
    }

    @ApplicationModuleListener
    void on(AccountReportsCounted event) {
        change(event.account(), account -> account.countReports(event.open(), event.total(), event.lastReportedAt(), event.revision()));
    }

    @Transactional(readOnly = true)
    public Optional<Suspension> suspension(AccountIdentifier id) {
        return find(id).flatMap(account -> account.suspension(clock.instant()));
    }

    @Transactional(readOnly = true)
    public boolean premium(AccountIdentifier id) {
        return find(id).flatMap(account -> account.premium(clock.instant())).isPresent();
    }

    @Transactional(readOnly = true)
    List<AccountIdentifier> toReinstate() {
        return accounts.findToReinstate(clock.instant());
    }

    @Transactional(readOnly = true)
    List<AccountIdentifier> withOverduePremium() {
        return accounts.findWithOverduePremium(clock.instant());
    }

    /**
     * Le compte du système existe dès le démarrage : il joue les entraînements et signe les décisions automatiques. Le staff est
     * alors exactement celui de la liste des administrateurs, le compte du système en plus.
     */
    @DomainEventHandler
    void on(ApplicationStartedEvent started) {
        if (accounts.findById(AccountIdentifier.SYSTEM).isEmpty()) {
            register(AccountIdentifier.SYSTEM, new Email("system@joutio.com"), null);
        }
        followAdminEmails();
    }

    private void followAdminEmails() {
        accounts.findByStaffIsTrueAndDeletedAtIsNull().stream()
                .filter(account -> !account.getId().equals(AccountIdentifier.SYSTEM))
                .filter(account -> !identity.adminEmails().contains(account.getEmail()))
                .forEach(account -> revokeStaff(account.getId()));
        identity.adminEmails().stream()
                .flatMap(email -> accounts.findByEmail(email).stream())
                .filter(account -> !account.isStaff())
                .forEach(account -> grantStaff(account.getId()));
    }

    private void change(AccountIdentifier id, UnaryOperator<Account> change) {
        accounts.save(change.apply(accounts.findForChangeById(id).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:user:notFound", "This account does not exist"))));
    }
}
