package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.StaffTopicsScreenService;
import com.joutio.screen.view.StaffTopicsScreen;
import com.joutio.topic.valueobject.StaffTopicFilter;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicFilter;
import com.joutio.topic.valueobject.TopicOrder;
import com.joutio.topic.valueobject.TopicScope;
import com.joutio.topic.valueobject.TopicStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** L'écran Sujets du staff, dans les apps, relu au signal {@code MODERATION}. */
@RestController
@RequiredArgsConstructor
class StaffTopicsScreenController {

    private final StaffTopicsScreenService screens;

    @GetMapping("/api/admin/screens/topics")
    StaffTopicsScreen staffTopics(@RequestAttribute PlayerIdentifier me,
                                  @RequestParam(defaultValue = "") @Size(max = 100) String q,
                                  @RequestParam(defaultValue = "") List<TopicCategory> categories,
                                  @RequestParam(defaultValue = "ALL") TopicScope scope,
                                  @RequestParam(required = false) Boolean official,
                                  @RequestParam(required = false) TopicStatus status,
                                  @RequestParam(required = false) Boolean closed,
                                  @RequestParam(defaultValue = "false") boolean todo,
                                  @RequestParam(defaultValue = "false") boolean reported,
                                  @RequestParam(defaultValue = "MOST_PLAYED") TopicsScreenController.Order sort,
                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        TopicFilter search = new TopicFilter(scope, me, q, Set.copyOf(categories));
        return screens.topics(me, new StaffTopicFilter(search, official, status, closed, null, null), todo, reported, TopicOrder.valueOf(sort.name()),
                PageRequest.of(page, size));
    }
}
