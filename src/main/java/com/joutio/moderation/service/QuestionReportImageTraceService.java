package com.joutio.moderation.service;

import com.joutio.media.spi.ImageTrace;
import com.joutio.moderation.repository.ReportedQuestions;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Un signalement, ouvert ou clos, garde l'image de la question telle qu'elle a été jouée : c'est sa preuve. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class QuestionReportImageTraceService implements ImageTrace {

    private final ReportedQuestions reported;

    @Override
    public Collection<String> kept(Collection<String> urls) {
        return reported.playedImagesAmong(urls);
    }
}
