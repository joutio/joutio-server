package com.joutio.progression.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
class LockerController {

    private final LockerService lockers;

    /** Sans traits : le style nu. */
    record WearAvatarRequest(@NotNull AvatarStyle style, @Nullable Map<String, String> traits) {}

    record WearTitleRequest(@NotBlank String topicId, @NotBlank String tier) {

        /** Un sujet qui n'est pas un UUID ou un palier inconnu est une requête invalide. */
        WornTitle title() {
            try {
                return new WornTitle(new TopicIdentifier(UUID.fromString(topicId)), TitleTier.valueOf(tier));
            } catch (IllegalArgumentException invalid) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid title", invalid);
            }
        }
    }

    @PutMapping("/api/me/locker/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void wearAvatar(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody WearAvatarRequest request) {
        lockers.wearAvatar(me, new Avatar(request.style(), request.traits() == null ? Map.of() : request.traits()));
    }

    @DeleteMapping("/api/me/locker/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void takeOffAvatar(@RequestAttribute PlayerIdentifier me) {
        lockers.takeOffAvatar(me);
    }

    @PutMapping("/api/me/locker/title")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void wearTitle(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody WearTitleRequest request) {
        lockers.wearTitle(me, request.title());
    }

    @DeleteMapping("/api/me/locker/title")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void takeOffTitle(@RequestAttribute PlayerIdentifier me) {
        lockers.takeOffTitle(me);
    }
}
