package com.joutio.matchmaking.service;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.joutio.matchmaking.event.RoomEvent.RoomScheduled;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;

class RoomClockServiceTests {

    final RoomService rooms = mock(RoomService.class);
    final TaskScheduler taskScheduler = mock(TaskScheduler.class);
    final RoomClockService clock = new RoomClockService(rooms, taskScheduler);

    @Test
    void theGameStartsAtTheAnnouncedTimeNotAtTheNextSecond() {
        RoomIdentifier room = new RoomIdentifier(UUID.randomUUID());
        Instant startsAt = Instant.parse("2026-12-31T12:00:04.250Z");
        clock.on(new RoomScheduled(room, List.of(), startsAt));
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        verify(taskScheduler).schedule(task.capture(), eq(startsAt));
        task.getValue().run();
        verify(rooms).start(room);
    }
}
