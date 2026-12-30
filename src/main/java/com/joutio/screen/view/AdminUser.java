package com.joutio.screen.view;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.entity.Suspension;
import com.joutio.identity.valueobject.AccountStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un compte vu par le staff, avec les compteurs des signalements qui le visent. */
public record AdminUser(PlayerIdentifier userId, String email, AccountStatus status, @Nullable Instant suspendedUntil,
                        Instant createdAt, boolean protectedAccount, boolean staff, int openReports, int totalReports, @Nullable Instant lastReportedAt) {

    /** Un compte supprimé n'a plus d'adresse : le staff en lit une qui ne désigne personne. */
    public static AdminUser of(Account account, Instant now) {
        return new AdminUser(new PlayerIdentifier(account.getId().id()),
                account.getEmail() == null ? "deleted-" + account.getId().id() + "@invalid.local" : account.getEmail().email(),
                account.status(now),
                account.suspension(now).map(Suspension::getUntil).orElse(null),
                account.getCreatedAt(),
                account.getId().equals(AccountIdentifier.SYSTEM),
                account.isStaff(),
                account.getOpenReports(),
                account.getTotalReports(),
                account.getLastReportedAt());
    }
}
