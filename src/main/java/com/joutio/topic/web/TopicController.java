package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicCreationService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicSheet;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicDescription;
import com.joutio.topic.valueobject.TopicName;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/api/topics")
@RequiredArgsConstructor
class TopicController {

    private final TopicService topics;
    private final TopicCreationService creation;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<TopicCreated> create(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody CreateTopicRequest request) {
        TopicIdentifier topic = creation.create(me, request.sheet());
        return ResponseEntity.created(URI.create("/api/screens/workshop/" + topic.id())).body(new TopicCreated(topic));
    }

    @PutMapping("/{topicId}/names/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void name(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language,
              @Valid @RequestBody UpdateTopicNameRequest request) {
        topics.rename(topicId, me, language, new TopicName(request.name()));
    }

    @PutMapping("/{topicId}/descriptions/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void description(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language,
                     @Valid @RequestBody UpdateTopicDescriptionRequest request) {
        topics.describe(topicId, me, language, new TopicDescription(request.description()));
    }

    @DeleteMapping("/{topicId}/descriptions/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearDescription(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language) {
        topics.describe(topicId, me, language, null);
    }

    @PutMapping("/{topicId}/titles/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void titles(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language,
                @Valid @RequestBody UpdateTopicTitlesRequest request) {
        topics.retitle(topicId, me, language, request.titles());
    }

    @PutMapping("/{topicId}/category")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void category(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                  @Valid @RequestBody UpdateTopicCategoryRequest request) {
        topics.categorize(topicId, me, request.category());
    }

    @PutMapping("/{topicId}/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void banner(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                @Valid @RequestBody UpdateTopicBannerRequest request) {
        topics.changeBanner(topicId, me, request.url());
    }

    @DeleteMapping("/{topicId}/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearBanner(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.changeBanner(topicId, me, null);
    }

    @PutMapping("/{topicId}/pictogram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void pictogram(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                   @Valid @RequestBody UpdateTopicPictogramRequest request) {
        topics.changePictogram(topicId, me, request.url());
    }

    @DeleteMapping("/{topicId}/pictogram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearPictogram(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.changePictogram(topicId, me, null);
    }

    @PutMapping("/{topicId}/publication")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void publish(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.publish(topicId, me);
    }

    @DeleteMapping("/{topicId}/publication")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unpublish(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.unpublish(topicId, me);
    }

    @DeleteMapping("/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.delete(topicId, me);
    }

    record TopicCreated(TopicIdentifier topicId) {}

    record CreateTopicRequest(@NotNull Map<Language, @NotBlank @Size(max = 255) String> names,
                              @NotNull Map<Language, @NotBlank @Size(max = 500) String> descriptions,
                              @Nullable TopicCategory category,
                              @Nullable @Size(max = 1024) String bannerUrl,
                              @Nullable @Size(max = 1024) String pictogramUrl,
                              @NotNull Map<Language, Map<TitleTier, String>> titles,
                              @NotNull List<QuestionController.@Valid CreateQuestionRequest> questions,
                              @NotNull List<TopicTeamController.@Valid AddTopicMemberRequest> members) {

        TopicSheet sheet() {
            Map<Language, TopicName> named = new EnumMap<>(Language.class);
            names.forEach((language, name) -> named.put(language, new TopicName(name)));
            Map<Language, TopicDescription> described = new EnumMap<>(Language.class);
            descriptions.forEach((language, description) -> described.put(language, new TopicDescription(description)));
            Map<PlayerIdentifier, TeamRole> invited = new LinkedHashMap<>();
            members.forEach(member -> invited.put(member.playerId(), member.role()));
            return new TopicSheet(named, described, category, bannerUrl, pictogramUrl, titles,
                    questions.stream().map(QuestionController.CreateQuestionRequest::proposed).toList(), invited);
        }
    }

    record UpdateTopicNameRequest(@NotBlank @Size(max = 255) String name) {}

    record UpdateTopicDescriptionRequest(@NotBlank @Size(max = 500) String description) {}

    record UpdateTopicTitlesRequest(@NotNull Map<TitleTier, String> titles) {}

    record UpdateTopicCategoryRequest(@NotNull TopicCategory category) {}

    record UpdateTopicBannerRequest(@NotBlank @Size(max = 1024) String url) {}

    record UpdateTopicPictogramRequest(@NotBlank @Size(max = 1024) String url) {}
}
