package com.joutio.screen.service;

import com.joutio.moderation.service.BugReportService;
import com.joutio.moderation.service.ContentNoticeService;
import com.joutio.moderation.service.PlayerReportService;
import com.joutio.screen.view.ModerationHomeScreen;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** L'entrée de Modération. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ModerationHomeScreenService {

    private final PlayerReportService reports;
    private final ContentNoticeService notices;
    private final BugReportService bugs;

    public ModerationHomeScreen home() {
        return new ModerationHomeScreen(reports.openPlayers(), notices.received(), bugs.open());
    }
}
