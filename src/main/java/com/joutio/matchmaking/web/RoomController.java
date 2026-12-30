package com.joutio.matchmaking.web;

import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
class RoomController {

    private final RoomService rooms;

    /** Un salon partagé, ou un entraînement, qui seul a une difficulté. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<RoomCreated> create(@RequestAttribute PlayerIdentifier me, @RequestBody @Valid CreateRoomRequest request) {
        if (request.type() == RoomType.SHARED && request.difficulty() != null) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:request:invalidParameter", "A shared room has no difficulty");
        }
        RoomIdentifier room = switch (request.type()) {
            case SHARED -> rooms.share(me, request.topicId());
            case BOT -> rooms.train(me, request.topicId(), request.difficulty() == null ? BotDifficulty.NORMAL : request.difficulty());
        };
        return ResponseEntity.created(URI.create("/api/screens/rooms/" + room.id())).body(new RoomCreated(room));
    }

    @DeleteMapping("/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@RequestAttribute PlayerIdentifier me, @PathVariable RoomIdentifier roomId) {
        rooms.cancel(roomId, me);
    }

    @PostMapping("/{roomId}/reminders")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remind(@RequestAttribute PlayerIdentifier me, @PathVariable RoomIdentifier roomId) {
        rooms.remind(roomId, me);
    }

    @PutMapping("/{roomId}/presence")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void enter(@RequestAttribute PlayerIdentifier me, @PathVariable RoomIdentifier roomId) {
        rooms.enter(roomId, me);
    }

    @DeleteMapping("/{roomId}/presence")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@RequestAttribute PlayerIdentifier me, @PathVariable RoomIdentifier roomId) {
        rooms.leave(roomId, me);
    }

    enum RoomType {SHARED, BOT}

    record CreateRoomRequest(@NotNull TopicIdentifier topicId, @NotNull RoomType type, @Nullable BotDifficulty difficulty) {}

    record RoomCreated(RoomIdentifier roomId) {}
}
