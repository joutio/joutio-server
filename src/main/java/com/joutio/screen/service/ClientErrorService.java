package com.joutio.screen.service;

import com.joutio.player.identifier.PlayerIdentifier;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.MinuteHasPassed;

/** Les erreurs que les apps remontent : comptées et journalisées, au plus 20 par minute et par joueur. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClientErrorService {

    private static final int PER_MINUTE = 20;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_ROUTE_LENGTH = 120;
    private static final Set<String> TYPES = Set.of("JS_ERROR", "UNHANDLED_REJECTION", "REACT_RENDER", "API_ERROR");
    private static final Pattern IDENTIFIER = Pattern.compile("/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}|\\d+)");

    private final MeterRegistry meters;
    private final Clock clock;
    /** La minute en cours de chaque joueur : en mémoire, perdue à un redémarrage. */
    private final Map<PlayerIdentifier, Window> windows = new ConcurrentHashMap<>();

    /** Rend {@code false} au-delà de la limite : l'erreur n'est alors ni comptée ni journalisée. */
    public boolean record(PlayerIdentifier player, String type, String message, String stack, String route, String buildId,
                          String source) {
        Instant now = clock.instant();
        Window window = windows.compute(player, (id, current) -> current == null || current.over(now)
                ? new Window(now, 1)
                : new Window(current.start(), current.errors() + 1));
        if (window.errors() > PER_MINUTE) {
            return false;
        }
        String knownType = TYPES.contains(type) ? type : "UNKNOWN";
        String path = path(route);
        // Aucun texte libre dans une étiquette : le message et la pile vont dans le journal.
        meters.counter("joutio.client.errors", "type", knownType, "route", path).increment();
        log.warn("client_error type={} route={} build={} source={} message={} stack={}",
                knownType, path, line(buildId), line(source), line(message), line(stack));
        return true;
    }

    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        windows.values().removeIf(window -> window.over(clock.instant()));
    }

    /** La route avec {@code {id}} à la place des identifiants. */
    private static String path(String route) {
        String path = IDENTIFIER.matcher(line(route).strip()).replaceAll("/{id}");
        return path.substring(0, Math.min(path.length(), MAX_ROUTE_LENGTH));
    }

    private static String line(String text) {
        return text.replace('\n', ' ').replace('\r', ' ');
    }

    private record Window(Instant start, int errors) {

        boolean over(Instant now) {
            return !now.isBefore(start.plus(WINDOW));
        }
    }
}
