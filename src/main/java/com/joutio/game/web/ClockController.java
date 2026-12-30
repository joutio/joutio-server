package com.joutio.game.web;

import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** L'heure du serveur : les apps calent leurs chronos dessus. */
@RestController
@RequiredArgsConstructor
class ClockController {

    private final Clock clock;

    @GetMapping("/api/clock")
    ResponseEntity<ServerTime> clock() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ServerTime.of(clock.instant()));
    }

    record ServerTime(Instant serverTime, long epochMillis) {

        static ServerTime of(Instant now) {
            return new ServerTime(now, now.toEpochMilli());
        }
    }
}
