package com.joutio.screen.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.RequestParam;
import com.joutio.screen.service.TopicSearchScreenService;
import com.joutio.screen.view.TopicsScreen;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicOrder;
import com.joutio.topic.valueobject.TopicScope;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

/** L'écran Sujets. */
@RestController
@RequiredArgsConstructor
class TopicsScreenController {

    /** Les tris que l'écran propose. */
    enum Order {POPULAR, MOST_PLAYED, RECENT}

    private final TopicSearchScreenService search;

    @GetMapping("/api/screens/topics")
    TopicsScreen topics(@RequestAttribute PlayerIdentifier me,
                        @RequestParam(defaultValue = "") @Size(max = 100) String q,
                        @RequestParam(defaultValue = "") List<TopicCategory> categories,
                        @RequestParam(defaultValue = "ALL") TopicScope scope,
                        @RequestParam(defaultValue = "MOST_PLAYED") Order sort,
                        @RequestParam(defaultValue = "0") @Min(0) int page,
                        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return search.topics(me, scope, q, Set.copyOf(categories), TopicOrder.valueOf(sort.name()), page, size);
    }
}
