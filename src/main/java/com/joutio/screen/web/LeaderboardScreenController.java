package com.joutio.screen.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import jakarta.validation.constraints.Pattern;
import java.time.YearMonth;
import com.joutio.screen.service.LeaderboardScreenService;
import com.joutio.screen.view.LeaderboardScreen;
import com.joutio.progression.valueobject.LeaderboardScope;
import com.joutio.topic.identifier.TopicIdentifier;
import org.jspecify.annotations.Nullable;

/** Tous les classements d'un sujet. */
@RestController
@RequiredArgsConstructor
class LeaderboardScreenController {

    private final LeaderboardScreenService leaderboards;

    @GetMapping("/api/screens/topics/{topicId}/leaderboard")
    LeaderboardScreen leaderboard(@RequestAttribute PlayerIdentifier me,
                                  @PathVariable TopicIdentifier topicId,
                                  @RequestParam(defaultValue = "ALL_TIME") LeaderboardScreen.Period period,
                                  @RequestParam(required = false) @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])") @Nullable String month,
                                  @RequestParam(defaultValue = "WORLD") LeaderboardScope scope,
                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return leaderboards.of(me, topicId, period, month == null ? null : YearMonth.parse(month), scope, page, size);
    }
}
