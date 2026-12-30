package com.joutio.screen.web;

import com.joutio.identity.valueobject.AccountReports;
import com.joutio.identity.valueobject.AccountStatus;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ModerationPlayersScreenService;
import com.joutio.screen.view.AdminUserRow;
import com.joutio.screen.view.StaffPlayerReportsScreen;
import com.joutio.screen.view.StaffPlayerScreen;
import com.joutio.screen.view.StaffPlayerSort;
import com.joutio.shared.valueobject.SearchResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Modération › Joueurs, dans les apps, relu au signal {@code MODERATION}. */
@RestController
@RequestMapping("/api/admin/screens")
@RequiredArgsConstructor
class ModerationPlayersScreenController {

    private final ModerationPlayersScreenService screens;

    @GetMapping("/players")
    SearchResponse<AdminUserRow> staffPlayers(@RequestParam(required = false) @Nullable @Size(max = 100) String q,
                                              @RequestParam(required = false) @Nullable AccountReports reports,
                                              @RequestParam(defaultValue = "") Set<PlayerReportReason> reasons,
                                              @RequestParam(required = false) @Nullable AccountStatus status,
                                              @RequestParam(defaultValue = "false") boolean premium,
                                              @RequestParam(defaultValue = "false") boolean staff,
                                              @RequestParam(defaultValue = "RECENT") StaffPlayerSort sort,
                                              @RequestParam(defaultValue = "0") @Min(0) int page,
                                              @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.players(q, reports, reasons, status, premium, staff, sort, page, size);
    }

    @GetMapping("/players/{userId}")
    StaffPlayerScreen staffPlayer(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier userId) {
        return screens.player(me, userId);
    }

    /** Le dossier du joueur que vise ce signalement : une notification ne porte que lui. */
    @GetMapping("/user-reports/{reportId}")
    StaffPlayerScreen reportedStaffPlayer(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerReportIdentifier reportId) {
        return screens.reported(me, reportId);
    }

    @GetMapping("/players/{userId}/reports")
    StaffPlayerReportsScreen staffPlayerReports(@PathVariable PlayerIdentifier userId,
                                                @RequestParam(defaultValue = "false") boolean closed,
                                                @RequestParam(required = false) @Nullable PlayerReportReason reason,
                                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                                @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.reports(userId, closed, reason, PageRequest.of(page, size));
    }
}
