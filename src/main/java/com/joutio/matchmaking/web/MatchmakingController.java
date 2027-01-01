package com.joutio.matchmaking.web;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.MatchmakingService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matchmakings")
@RequiredArgsConstructor
class MatchmakingController {

    private final MatchmakingService matchmakings;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<MatchmakingCreated> create(@RequestAttribute PlayerIdentifier me, @RequestBody CreateMatchmakingRequest request) {
        MatchmakingIdentifier matchmaking = matchmakings.create(me, request.topicId());
        return ResponseEntity.created(URI.create("/api/screens/matchmakings/" + matchmaking.id())).body(new MatchmakingCreated(matchmaking));
    }

    @PutMapping("/{matchmakingId}/search")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void start(@RequestAttribute PlayerIdentifier me, @PathVariable MatchmakingIdentifier matchmakingId) {
        matchmakings.start(matchmakingId, me);
    }

    /** Jouer contre le joueur de cette recherche. */
    @PostMapping("/{matchmakingId}/room")
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<MatchmakingRoomOpened> choose(@RequestAttribute PlayerIdentifier me, @PathVariable MatchmakingIdentifier matchmakingId) {
        RoomIdentifier room = matchmakings.choose(matchmakingId, me);
        return ResponseEntity.created(URI.create("/api/screens/rooms/" + room.id())).body(new MatchmakingRoomOpened(room));
    }

    @DeleteMapping("/{matchmakingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@RequestAttribute PlayerIdentifier me, @PathVariable MatchmakingIdentifier matchmakingId) {
        matchmakings.cancel(matchmakingId, me);
    }

    /** Sans sujet, la recherche est au hasard. */
    record CreateMatchmakingRequest(@Nullable TopicIdentifier topicId) {}

    record MatchmakingRoomOpened(RoomIdentifier roomId) {}

    record MatchmakingCreated(MatchmakingIdentifier matchmakingId) {}
}
