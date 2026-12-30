package com.joutio.game.service;

import com.joutio.game.repository.Games;
import com.joutio.media.spi.ImageTrace;
import java.util.Collection;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Une partie garde les images de ses questions et de son sujet, telles qu'elles étaient à son début. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class GameImageTraceService implements ImageTrace {

    private final Games games;

    @Override
    public Collection<String> kept(Collection<String> urls) {
        return Stream.of(games.questionImagesAmong(urls), games.bannersAmong(urls), games.pictogramsAmong(urls))
                .flatMap(Collection::stream)
                .distinct()
                .toList();
    }
}
