package com.joutio.screen.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.service.PlayerProgressService;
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

    private final PlayerProgressService progress;
    private final AvatarScreenService avatar;

    public StreakScreen of(PlayerIdentifier me, @Nullable LocalDate from, @Nullable LocalDate to) {
        ActivityWindow window = progress.window(from, to);
        PlayerProgress played = progress.of(me);
        return new StreakScreen(
                progress.dayStreak(me),
                played.getBestDayStreak(),
                progress.activeDays(me),
                window.from(),
                window.to(),
                progress.playedDays(me, window).stream().map(it -> new ActivityDay(it.day(), Math.toIntExact(it.games()))).toList(),
                avatar.micah(me));
    }
}
