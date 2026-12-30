package com.joutio.screen.web;

import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ContentNoticesScreenService;
import com.joutio.screen.view.ContentNoticeScreen;
import com.joutio.screen.view.ContentNoticesScreen;
import com.joutio.screen.view.ModerationSort;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Modération › Contenus, dans les apps, relu au signal {@code MODERATION}. */
@RestController
@RequestMapping("/api/admin/screens/content-notices")
@RequiredArgsConstructor
class ContentNoticesScreenController {

    private final ContentNoticesScreenService screens;

    @GetMapping
    ContentNoticesScreen contentNotices(@RequestAttribute PlayerIdentifier me,
                                        @RequestParam(required = false) @Nullable TopicIdentifier topicId,
                                        @RequestParam(defaultValue = "false") boolean decided,
                                        @RequestParam(defaultValue = "RECENT") ModerationSort sort,
                                        @RequestParam(defaultValue = "0") @Min(0) int page,
                                        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.notices(me, topicId, decided, sort, page, size);
    }

    @GetMapping("/{noticeId}")
    ContentNoticeScreen contentNotice(@RequestAttribute PlayerIdentifier me, @PathVariable ContentNoticeIdentifier noticeId) {
        return screens.notice(me, noticeId);
    }
}
