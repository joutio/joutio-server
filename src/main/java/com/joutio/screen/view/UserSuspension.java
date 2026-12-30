package com.joutio.screen.view;

import com.joutio.identity.entity.Suspension;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SuspensionIdentifier;
import com.joutio.identity.valueobject.ReinstatementReason;
import com.joutio.identity.valueobject.SuspensionReason;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Une suspension telle que le staff la lit, notes internes et auteurs compris. */
public record UserSuspension(SuspensionIdentifier suspensionId, SuspensionReason reason, @Nullable String note, AccountIdentifier suspendedBy,
                             Instant suspendedAt, @Nullable Instant suspendedUntil, @Nullable Instant reinstatedAt,
                             @Nullable AccountIdentifier reinstatedBy, @Nullable ReinstatementReason reinstatementReason,
                             @Nullable String reinstatementNote) {

    public static UserSuspension of(Suspension it) {
        return new UserSuspension(it.getId(), it.getReason(), it.getNote() == null ? null : it.getNote().note(), it.getSuspendedBy().getId(),
                it.getSince(), it.getUntil(), it.getReinstatedAt(), it.getReinstatedBy() == null ? null : it.getReinstatedBy().getId(),
                it.getReinstatementReason(), it.getReinstatementNote() == null ? null : it.getReinstatementNote().note());
    }
}
