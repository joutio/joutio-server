package com.joutio.screen.view;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicAction;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicStatus;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Mon sujet : le sujet dans toutes ses langues, ce que le lecteur peut en faire, ses compteurs et son équipe. {@code openNotices} :
 * les notifications qui le visent et attendent une décision, absent pour qui n'est pas du staff.
 */
public record WorkshopTopicScreen(TopicIdentifier topicId, Map<Language, String> names, Map<Language, String> descriptions,
                                  @Nullable TopicCategory category, @Nullable String bannerUrl, @Nullable String pictogramUrl,
                                  Map<Language, Map<TitleTier, String>> titles, TopicStatus status, boolean official, boolean closed,
                                  @Nullable String closedReason, @Nullable TeamRole role, Set<TopicAction> actions, boolean frozen,
                                  PlayableItem playable, QuestionCountItem questions, int moderationTodo, @Nullable Long openNotices, List<TeamMemberItem> members,
                                  List<TierItem> tiers, @Nullable OwnQuestionsItem ownQuestions) {

    public record PlayableItem(int count, int minimum) {}

    public record TierItem(TitleTier tier, int xpThreshold) {}
}
