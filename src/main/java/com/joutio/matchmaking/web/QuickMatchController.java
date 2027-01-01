package com.joutio.matchmaking.web;

import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.QuickMatchService;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class QuickMatchController {

    private final QuickMatchService quickMatches;

    /** Ouvrir sa partie rapide, ou en changer le sujet. */
    @PutMapping("/api/me/quick-match")
    QuickMatchOpen open(@RequestAttribute PlayerIdentifier me, @RequestBody OpenQuickMatchRequest request) {
        return new QuickMatchOpen(quickMatches.open(me, request.topicId()));
    }

    @DeleteMapping("/api/me/quick-match")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@RequestAttribute PlayerIdentifier me) {
        quickMatches.close(me);
    }

    @PutMapping("/api/me/quick-match/availability")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void become(@RequestAttribute PlayerIdentifier me, @RequestBody AvailabilityRequest request) {
        quickMatches.become(me, request.availability());
    }

    /** Jouer contre le joueur de cette partie rapide. */
    @PostMapping("/api/quick-matches/{quickMatchId}/room")
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<QuickMatchRoomOpened> join(@RequestAttribute PlayerIdentifier me, @PathVariable QuickMatchIdentifier quickMatchId) {
        RoomIdentifier room = quickMatches.join(quickMatchId, me);
        return ResponseEntity.created(URI.create("/api/screens/rooms/" + room.id())).body(new QuickMatchRoomOpened(room));
    }

    /** Sans sujet, elle est au hasard. */
    record OpenQuickMatchRequest(@Nullable TopicIdentifier topicId) {}

    record AvailabilityRequest(Availability availability) {}

    record QuickMatchOpen(QuickMatchIdentifier quickMatchId) {}

    record QuickMatchRoomOpened(RoomIdentifier roomId) {}
}
