package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.SocialScreenService;
import com.joutio.screen.view.SocialScreen;
import com.joutio.screen.view.SocialSort;
import com.joutio.screen.view.SocialTab;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Le Social. */
@RestController
@RequiredArgsConstructor
class SocialScreenController {

    private final SocialScreenService social;

    @GetMapping("/api/screens/social")
    SocialScreen social(@RequestAttribute PlayerIdentifier me,
                        @RequestParam(defaultValue = "FOLLOWING") SocialTab tab,
                        @RequestParam(defaultValue = "") @Size(max = 100) String q,
                        @RequestParam(defaultValue = "PRESENCE") SocialSort sort,
                        @RequestParam(defaultValue = "0") @Min(0) int page,
                        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return social.of(me, tab, q, sort, page, size);
    }
}
