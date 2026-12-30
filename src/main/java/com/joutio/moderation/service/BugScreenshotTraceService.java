package com.joutio.moderation.service;

import com.joutio.media.spi.ImageTrace;
import com.joutio.moderation.repository.BugReports;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Un bug, ouvert ou traité, garde sa capture d'écran. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class BugScreenshotTraceService implements ImageTrace {

    private final BugReports bugs;

    @Override
    public Collection<String> kept(Collection<String> urls) {
        return bugs.screenshotsAmong(urls);
    }
}
