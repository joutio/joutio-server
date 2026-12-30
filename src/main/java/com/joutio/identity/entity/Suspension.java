package com.joutio.identity.entity;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SuspensionIdentifier;
import com.joutio.identity.valueobject.ModerationNote;
import com.joutio.identity.valueobject.ReinstatementReason;
import com.joutio.identity.valueobject.SuspensionReason;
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

/** Une suspension du compte, jusqu'à {@code until} ou sans limite ; elle finit par une réintégration, décidée ou par échéance. */
@Getter
public class Suspension implements Entity<Account, SuspensionIdentifier> {

    private final SuspensionIdentifier id;
    private final @Enumerated(EnumType.STRING) SuspensionReason reason;
    private final @Nullable ModerationNote note;
    private final Association<Account, AccountIdentifier> suspendedBy;
    private final Instant since;
    private final @Nullable Instant until;
    private @Nullable Instant reinstatedAt;
    private @Nullable Association<Account, AccountIdentifier> reinstatedBy;
    private @Nullable @Enumerated(EnumType.STRING) ReinstatementReason reinstatementReason;
    private @Nullable @AttributeOverride(name = "note", column = @Column(name = "reinstatement_note")) ModerationNote reinstatementNote;

    public Suspension(SuspensionReason reason, @Nullable ModerationNote note, AccountIdentifier by, Instant since, @Nullable Instant until) {
        this.id = new SuspensionIdentifier(UUID.randomUUID());
        this.reason = reason;
        this.note = note;
        this.suspendedBy = Association.forId(by);
        this.since = since;
        this.until = until;
    }

    public boolean effective(Instant now) {
        return reinstatedAt == null && (until == null || until.isAfter(now));
    }

    public boolean overdue(Instant now) {
        return reinstatedAt == null && until != null && !until.isAfter(now);
    }

    public void reinstate(ReinstatementReason why, @Nullable ModerationNote note, AccountIdentifier by, Instant now) {
        reinstatementReason = why;
        reinstatementNote = note;
        reinstatedBy = Association.forId(by);
        reinstatedAt = now;
    }
}
