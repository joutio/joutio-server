package com.joutio.screen.view;

import com.joutio.moderation.valueobject.PlayerReasonCount;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Le dossier d'un joueur pour le staff : son compte, sa suspension et son droit Premium en cours, son profil, les deux
 * historiques du plus récent au plus ancien. Des signalements, il ne porte que le nombre, les motifs des ouverts et les
 * derniers ouverts : {@link StaffPlayerReportsScreen} les liste tous. {@code actions} : ce que le staff peut en faire maintenant.
 */
public record StaffPlayerScreen(AdminUser account, @Nullable UserSuspension currentSuspension, @Nullable UserPremium currentPremium,
                                @Nullable AdminProfileItem profile, List<UserSuspension> suspensions, List<UserPremium> premiums,
                                int openReports, int closedReports, List<PlayerReasonCount> openReasons, List<AdminUserReportItem> latestReports,
                                Set<StaffPlayerAction> actions) {}
