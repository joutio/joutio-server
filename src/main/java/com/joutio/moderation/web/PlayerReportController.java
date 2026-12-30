package com.joutio.moderation.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import com.joutio.player.identifier.PlayerIdentifier;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import jakarta.validation.constraints.NotEmpty;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.service.PlayerReportService;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.moderation.valueobject.ReportOutcome;
import java.util.Set;

@RestController
@RequiredArgsConstructor
class PlayerReportController {

    private final PlayerReportService reports;

    @PostMapping("/api/players/{playerId}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier playerId, @Valid @RequestBody ReportPlayerRequest request) {
        reports.report(me, playerId, request.reasons(), request.comment(), request.gameId());
    }

    @PutMapping("/api/admin/user-report-threads/{threadId}/reports/{reportId}/resolution")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resolve(@RequestAttribute PlayerIdentifier me, @PathVariable ReportedPlayerIdentifier threadId,
                 @PathVariable PlayerReportIdentifier reportId, @Valid @RequestBody ResolveUserReportRequest request) {
        reports.resolve(threadId, reportId, request.resolution(), request.note(), me);
    }

    @PutMapping("/api/admin/users/{userId}/reports/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier userId, @Valid @RequestBody CloseOpenUserReportsRequest request) {
        reports.close(userId, request.outcome(), request.note(), me);
    }

    record ReportPlayerRequest(@NotEmpty Set<PlayerReportReason> reasons, @Nullable @Size(max = 500) String comment,
                               @Nullable GameIdentifier gameId) {}

    record ResolveUserReportRequest(@NotNull ReportOutcome resolution, @Nullable @Size(max = 500) String note) {}

    record CloseOpenUserReportsRequest(@NotNull ReportOutcome outcome, @Nullable @Size(max = 500) String note) {}
}
