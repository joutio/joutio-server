package com.joutio.screen.web;

import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.RoomScreenService;
import com.joutio.screen.view.RoomScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** L'écran d'un salon. */
@RestController
@RequiredArgsConstructor
class RoomScreenController {

    private final RoomScreenService rooms;

    @GetMapping("/api/screens/rooms/{roomId}")
    RoomScreen read(@RequestAttribute PlayerIdentifier me, @PathVariable RoomIdentifier roomId) {
        return rooms.of(me, roomId);
    }
}
