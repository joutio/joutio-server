package com.joutio.moderation.event;

import com.joutio.identity.event.AccountReportsCounted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Ce qui arrive aux signalements d'un joueur. */
public sealed interface PlayerReportEvent extends AccountReportsCounted {

    ReportedPlayerIdentifier reportedPlayer();

    PlayerIdentifier player();

    @Override
    default AccountIdentifier account() {
        return new AccountIdentifier(player().id());
    }

    record PlayerReported(ReportedPlayerIdentifier reportedPlayer, PlayerReportIdentifier report, PlayerIdentifier player, int open,
                          int total, @Nullable Instant lastReportedAt, long revision) implements PlayerReportEvent {}

    record PlayerReportReviewed(ReportedPlayerIdentifier reportedPlayer, PlayerReportIdentifier report, PlayerIdentifier player, int open,
                                int total, @Nullable Instant lastReportedAt, long revision) implements PlayerReportEvent {}

    /** Les signalements envoyés par un compte supprimé sont effacés. */
    record PlayerReportsErased(ReportedPlayerIdentifier reportedPlayer, PlayerIdentifier player, int open, int total,
                               @Nullable Instant lastReportedAt, long revision) implements PlayerReportEvent {}
}
