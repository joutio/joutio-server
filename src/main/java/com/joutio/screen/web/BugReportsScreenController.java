package com.joutio.screen.web;

import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.screen.service.BugReportsScreenService;
import com.joutio.screen.view.BugReportScreen;
import com.joutio.screen.view.BugReportsScreen;
import com.joutio.screen.view.ModerationSort;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Modération › Bugs, dans les apps, relu au signal {@code MODERATION}. */
@RestController
@RequestMapping("/api/admin/screens/bug-reports")
@RequiredArgsConstructor
class BugReportsScreenController {

    private final BugReportsScreenService screens;

    @GetMapping
    BugReportsScreen bugReports(@RequestParam(defaultValue = "false") boolean closed,
                                @RequestParam(defaultValue = "RECENT") ModerationSort sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.bugs(closed, sort, page, size);
    }

    @GetMapping("/{bugId}")
    BugReportScreen bugReport(@PathVariable BugReportIdentifier bugId) {
        return screens.bug(bugId);
    }
}
