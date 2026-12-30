package com.joutio.screen.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.RequestParam;
import com.joutio.screen.service.HomeScreenService;
import com.joutio.screen.view.FollowedTopicsScreen;
import com.joutio.screen.view.HomeScreen;
import com.joutio.topic.valueobject.TopicCategory;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.List;

/** L'Accueil et son onglet Suivis. */
@RestController
@RequiredArgsConstructor
class HomeScreenController {

    private final HomeScreenService home;

    @GetMapping("/api/screens/home")
    HomeScreen home(@RequestAttribute PlayerIdentifier me) {
        return home.home(me);
    }

    @GetMapping("/api/screens/home/followed")
    FollowedTopicsScreen followed(@RequestAttribute PlayerIdentifier me,
                                  @RequestParam(defaultValue = "") @Size(max = 20) List<TopicCategory> categories,
                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return home.followed(me, Set.copyOf(categories), page, size);
    }
}
