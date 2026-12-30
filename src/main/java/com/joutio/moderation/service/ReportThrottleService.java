package com.joutio.moderation.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;

/** Cinq envois par heure d'un même formulaire et d'un même expéditeur. En mémoire de chaque instance, perdus à un redémarrage. */
@Service
@RequiredArgsConstructor
class ReportThrottleService {

    private static final int MAX_PER_WINDOW = 5;
    private static final Duration WINDOW = Duration.ofHours(1);

    record Sender(String form, String address) {}

    private final Clock clock;
    private final Map<Sender, Deque<Instant>> recent = new ConcurrentHashMap<>();

    /** Faux si l'expéditeur a épuisé ses envois ; sinon celui-ci est compté. */
    boolean admits(Sender sender) {
        Instant now = clock.instant();
        AtomicBoolean admitted = new AtomicBoolean();
        recent.compute(sender, (key, sent) -> {
            Deque<Instant> kept = sent == null ? new ArrayDeque<>() : sent;
            while (!kept.isEmpty() && kept.peekFirst().isBefore(now.minus(WINDOW))) {
                kept.pollFirst();
            }
            if (kept.size() < MAX_PER_WINDOW) {
                kept.addLast(now);
                admitted.set(true);
            }
            return kept;
        });
        return admitted.get();
    }
}
