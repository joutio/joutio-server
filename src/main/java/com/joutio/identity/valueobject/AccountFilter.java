package com.joutio.identity.valueobject;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Les comptes cherchés par le staff ; les critères se cumulent. Le texte désigne une adresse qui le contient, un des comptes
 * {@code named} (ceux dont le pseudonyme le contient, que l'appelant a cherchés) ou un identifiant exact.
 *
 * @param among    les seuls comptes admis, tous s'il est absent
 * @param statuses les statuts admis, tous s'il est vide
 * @param premium  seulement les comptes qui ont un droit Premium en cours, même suspendus
 * @param staff    seulement les comptes du staff
 */
public record AccountFilter(@Nullable String text,
                            Set<AccountIdentifier> named,
                            @Nullable Set<AccountIdentifier> among,
                            Set<AccountStatus> statuses,
                            @Nullable AccountReports reports,
                            boolean premium,
                            boolean staff) implements ValueObject {

    private static final Pattern IDENTIFIER = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    public AccountFilter {
        text = text == null || text.isBlank() ? null : text.strip();
        named = Set.copyOf(named);
        among = among == null ? null : Set.copyOf(among);
        statuses = Set.copyOf(statuses);
    }

    /**
     * Un statut se juge à l'instant {@code now}.
     */
    public Specification<Account> of(Instant now) {
        return (account, query, criteria) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (text != null) {
                predicates.add(matches(account, criteria, text));
            }
            if (among != null) {
                predicates.add(account.get("id").in(among));
            }
            if (!statuses.isEmpty()) {
                predicates.add(criteria.or(statuses.stream().map(status -> is(status, account, query, criteria, now)).toList()));
            }
            if (reports != null) {
                predicates.add(switch (reports) {
                    case ANY -> criteria.greaterThan(account.get("totalReports"), 0);
                    case OPEN -> criteria.greaterThan(account.get("openReports"), 0);
                    case CLOSED ->
                            criteria.and(criteria.greaterThan(account.get("totalReports"), 0), criteria.equal(account.get("openReports"), 0));
                });
            }
            if (premium) {
                predicates.add(criteria.exists(premiums(account, query, criteria, now)));
            }
            if (staff) {
                predicates.add(criteria.isTrue(account.get("staff")));
            }
            return criteria.and(predicates);
        };
    }

    private static Predicate is(AccountStatus status, Root<Account> account, CriteriaQuery<?> query, CriteriaBuilder criteria, Instant now) {
        return switch (status) {
            case DELETED -> criteria.isNotNull(account.get("deletedAt"));
            case SUSPENDED ->
                    criteria.and(criteria.isNull(account.get("deletedAt")), criteria.exists(suspensions(account, query, criteria, now)));
            case ACTIVE ->
                    criteria.and(criteria.isNull(account.get("deletedAt")), criteria.exists(suspensions(account, query, criteria, now)).not());
        };
    }

    private Predicate matches(Root<Account> account, CriteriaBuilder criteria, String text) {
        String pattern = "%" + text.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        List<Predicate> any = new ArrayList<>();
        any.add(criteria.like(account.get("email").get("email"), pattern, '\\'));
        List<AccountIdentifier> ids = new ArrayList<>(named);
        if (IDENTIFIER.matcher(text).matches()) {
            ids.add(new AccountIdentifier(UUID.fromString(text)));
        }
        if (!ids.isEmpty()) {
            any.add(account.get("id").in(ids));
        }
        return criteria.or(any);
    }

    /**
     * Ses suspensions en cours.
     */
    private static Subquery<Integer> suspensions(Root<Account> account, CriteriaQuery<?> query, CriteriaBuilder criteria, Instant now) {
        Subquery<Integer> found = query.subquery(Integer.class);
        Join<Object, Object> suspension = found.correlate(account).join("suspensions");
        return found.select(criteria.literal(1)).where(
                criteria.isNull(suspension.get("reinstatedAt")),
                criteria.or(criteria.isNull(suspension.get("until")), criteria.greaterThan(suspension.<Instant>get("until"), now)));
    }

    /**
     * Ses droits Premium en cours.
     */
    private static Subquery<Integer> premiums(Root<Account> account, CriteriaQuery<?> query, CriteriaBuilder criteria, Instant now) {
        Subquery<Integer> found = query.subquery(Integer.class);
        Join<Object, Object> premium = found.correlate(account).join("premiums");
        return found.select(criteria.literal(1)).where(
                criteria.isNull(premium.get("revokedAt")),
                criteria.isNull(premium.get("expiredAt")),
                criteria.or(criteria.isNull(premium.get("until")), criteria.greaterThan(premium.<Instant>get("until"), now)));
    }
}
