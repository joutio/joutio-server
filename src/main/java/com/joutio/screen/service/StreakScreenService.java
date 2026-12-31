package com.joutio.screen.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.service.DuelGainsService;
import com.joutio.progression.service.PlayerStatisticsService;
import com.joutio.progression.valueobject.ActivityWindow;
import com.joutio.screen.view.ActivityDay;
import com.joutio.screen.view.StreakScreen;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

/** La Série. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StreakScreenService {

    private final PlayerStatisticsService statistics;
    private final DuelGainsService gains;

    public StreakScreen of(PlayerIdentifier me, @Nullable LocalDate from, @Nullable LocalDate to) {
        ActivityWindow window = gains.window(from, to);
        return new StreakScreen(
                statistics.dayStreak(me),
                statistics.of(me).getBestDayStreak(),
                gains.activeDays(me),
                window.from(),
                window.to(),
                gains.playedDays(me, window).stream().map(it -> new ActivityDay(it.day(), Math.toIntExact(it.games()))).toList());
    }
}
