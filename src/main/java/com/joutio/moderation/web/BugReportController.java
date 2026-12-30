package com.joutio.moderation.web;

import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.moderation.service.BugReportService;
import com.joutio.moderation.valueobject.BugDescription;
import com.joutio.moderation.valueobject.BugPlatform;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Signaler un bug, depuis une app ou depuis le site, et le dire traité. */
@RestController
@RequiredArgsConstructor
class BugReportController {

    private final BugReportService bugs;

    @PostMapping("/api/bug-reports")
    @ResponseStatus(HttpStatus.CREATED)
    BugReportReceipt report(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody ReportBugRequest request) {
        return new BugReportReceipt(bugs.report(me, new BugDescription(request.description()), request.platform(), request.appVersion(),
                request.clientVersion(), request.device(), request.screenshotUrl()));
    }

    @PostMapping("/api/public/bug-reports")
    @ResponseStatus(HttpStatus.ACCEPTED)
    BugReportReceipt submit(@Valid @RequestBody SubmitBugRequest request, HttpServletRequest http) {
        boolean trapped = request.website() != null && !request.website().isBlank();
        return new BugReportReceipt(bugs.receive(new BugDescription(request.description()), request.email(), request.device(),
                trapped, ClientAddress.of(http)));
    }

    @PostMapping("/api/admin/bug-reports/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@RequestAttribute PlayerIdentifier me, @PathVariable BugReportIdentifier id) {
        bugs.close(id, me);
    }

    record ReportBugRequest(@NotNull String description, @NotNull BugPlatform platform, @Size(max = 40) @Nullable String appVersion,
                            @Size(max = 40) @Nullable String clientVersion, @Size(max = 300) @Nullable String device, @Size(max = 1024) @Nullable String screenshotUrl) {}

    /** {@code website} est un champ piège, invisible : seul un robot le remplit. */
    record SubmitBugRequest(@NotNull String description, @Email @Size(max = 254) @Nullable String email, @Size(max = 300) @Nullable String device, @Size(max = 200) @Nullable String website) {}

    record BugReportReceipt(BugReportIdentifier id) {}
}
