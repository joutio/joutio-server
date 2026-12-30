package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ProfileScreenService;
import com.joutio.screen.view.PlayedTopicItem;
import com.joutio.screen.view.ProfileEditScreen;
import com.joutio.screen.view.ProfileScreen;
import com.joutio.shared.valueobject.SearchResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Mon profil, son édition et ses sujets joués. */
@RestController
@RequiredArgsConstructor
class ProfileScreenController {

    private final ProfileScreenService profile;

    @GetMapping("/api/screens/profile")
    ProfileScreen profile(@RequestAttribute PlayerIdentifier me) {
        return profile.profile(me);
    }

    @GetMapping("/api/screens/profile/edit")
    ProfileEditScreen edit(@RequestAttribute PlayerIdentifier me) {
        return profile.edit(me);
    }

    @GetMapping("/api/screens/profile/topics")
    SearchResponse<PlayedTopicItem> topics(@RequestAttribute PlayerIdentifier me,
                        @RequestParam(defaultValue = "0") @Min(0) int page,
                        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return profile.playedTopics(me, page, size);
    }
}
