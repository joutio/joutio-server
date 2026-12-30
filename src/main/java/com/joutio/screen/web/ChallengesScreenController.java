package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ChallengesScreenService;
import com.joutio.screen.view.ChallengeSort;
import com.joutio.screen.view.ChallengesScreen;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** L'écran Défis. */
@RestController
@RequiredArgsConstructor
class ChallengesScreenController {

    private final ChallengesScreenService challenges;

    @GetMapping("/api/screens/challenges")
    ChallengesScreen challenges(@RequestAttribute PlayerIdentifier me,
                        @RequestParam(defaultValue = "EXPIRY") ChallengeSort sort,
                        @RequestParam(defaultValue = "0") @Min(0) int page,
                        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return challenges.of(me, sort, page, size);
    }
}
