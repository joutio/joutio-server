package com.joutio.identity.entity;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.PremiumIdentifier;
import com.joutio.identity.valueobject.ModerationNote;
import com.joutio.identity.valueobject.PremiumSource;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

/** Un droit Premium accordé, jusqu'à {@code until} ou sans échéance, tant qu'il n'est ni retiré ni échu. */
@Getter
public class Premium implements Entity<Account, PremiumIdentifier> {

    private final PremiumIdentifier id;
    private final @Enumerated(EnumType.STRING) PremiumSource source;
    private final Association<Account, AccountIdentifier> grantedBy;
    private final Instant grantedAt;
    private final @Nullable Instant until;
    private @Nullable Instant expiredAt;
    private @Nullable Instant revokedAt;
    private @Nullable Association<Account, AccountIdentifier> revokedBy;
    private @Nullable @AttributeOverride(name = "note", column = @Column(name = "revocation_note")) ModerationNote revocationNote;

    public Premium(PremiumSource source, AccountIdentifier by, Instant now, @Nullable Instant until) {
        this.id = new PremiumIdentifier(UUID.randomUUID());
        this.source = source;
        this.grantedBy = Association.forId(by);
        this.grantedAt = now;
        this.until = until;
    }

    public boolean active(Instant now) {
        return revokedAt == null && expiredAt == null && (until == null || until.isAfter(now));
    }

    public boolean overdue(Instant now) {
        return revokedAt == null && expiredAt == null && until != null && !until.isAfter(now);
    }

    public void revoke(@Nullable ModerationNote note, AccountIdentifier by, Instant now) {
        revocationNote = note;
        revokedBy = Association.forId(by);
        revokedAt = now;
    }

    public void expire() {
        expiredAt = until;
    }
}
