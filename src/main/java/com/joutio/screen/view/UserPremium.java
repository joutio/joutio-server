package com.joutio.screen.view;

import com.joutio.identity.entity.Premium;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.PremiumIdentifier;
import com.joutio.identity.valueobject.PremiumSource;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un droit Premium tel que le staff le lit, note interne et auteurs compris. */
public record UserPremium(PremiumIdentifier premiumId, PremiumSource source, @Nullable Instant premiumUntil, AccountIdentifier grantedBy,
                          Instant grantedAt, @Nullable Instant revokedAt, @Nullable AccountIdentifier revokedBy,
                          @Nullable String revocationNote) {

    public static UserPremium of(Premium it) {
        return new UserPremium(it.getId(), it.getSource(), it.getUntil(), it.getGrantedBy().getId(), it.getGrantedAt(), it.getRevokedAt(),
                it.getRevokedBy() == null ? null : it.getRevokedBy().getId(),
                it.getRevocationNote() == null ? null : it.getRevocationNote().note());
    }
}
