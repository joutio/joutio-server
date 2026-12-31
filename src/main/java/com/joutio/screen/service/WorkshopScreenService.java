package com.joutio.screen.service;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.CreationQuotaItem;
import com.joutio.screen.view.OwnQuestionsItem;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.SameNameScreen;
import com.joutio.screen.view.QuestionCountItem;
import com.joutio.screen.view.TeamCandidatesScreen;
import com.joutio.screen.view.TeamMemberItem;
import com.joutio.screen.view.TeamScreen;
import com.joutio.screen.view.TopicItem;
import com.joutio.screen.view.WorkshopScreen;
import com.joutio.screen.view.WorkshopTopicItem;
import com.joutio.screen.view.WorkshopTopicScreen;
import com.joutio.screen.view.WorkshopTopicScreen.PlayableItem;
import com.joutio.screen.view.WorkshopTopicScreen.TierItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.entity.TopicMember;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicPlan;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import com.joutio.moderation.service.ContentNoticeService;
import com.joutio.moderation.service.QuestionReportService;
import com.joutio.topic.valueobject.TopicRules;
import org.springframework.data.domain.Pageable;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

/** Les écrans de l'atelier : Mes sujets, Nom, Mon sujet et l'Équipe. Les droits viennent du sujet. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorkshopScreenService {

    private static final int CANDIDATES = 20;

    private final TopicService topics;
    private final QuestionService questions;
    private final PlayerService players;
    private final DuelPlayerService cards;
    private final PlayerRowService rows;
    private final QuestionReportService reports;
    private final ContentNoticeService notices;

    /** Les choses à faire : les sujets que le joueur modère et qui attendent. Ses sujets : gérés d'abord, puis rédigés. */
    public WorkshopScreen mine(PlayerIdentifier me, int page, int size) {
        Language language = language(me);
        SearchResponse<WorkshopTopicItem> mine = SearchResponse.of(
                topics.memberships(me, PageRequest.of(page, size)),
                topic -> item(topic, me, language));
        List<WorkshopTopicItem> todo = topics.memberships(me, Pageable.unpaged()).stream()
                .map(topic -> item(topic, me, language))
                .filter(item -> item.todo() > 0)
                .toList();
        return new WorkshopScreen(quota(me), todo, mine, tiers());
    }

    private static List<TierItem> tiers() {
        return Arrays.stream(TitleTier.values()).map(tier -> new TierItem(tier, tier.getXp())).toList();
    }

    public SameNameScreen sameName(PlayerIdentifier me, String name) {
        Language language = language(me);
        TopicItem sameName = topics.publishedNamed(name).map(topic -> TopicItem.of(topic, language)).orElse(null);
        return new SameNameScreen(sameName);
    }

    public WorkshopTopicScreen topic(PlayerIdentifier me, TopicIdentifier id) {
        Topic topic = topics.workshop(id, me);
        Requester by = topics.requester(me);
        CreatorStanding standing = topics.standing(topic);
        boolean frozen = topic.frozen(standing);

        Map<Language, String> names = new EnumMap<>(Language.class);
        topic.getNames().forEach((language, name) -> names.put(language, name.name()));
        Map<Language, String> descriptions = new EnumMap<>(Language.class);
        topic.getDescriptions().forEach((language, description) -> descriptions.put(language, description.description()));
        Map<Language, Map<TitleTier, String>> titles = new EnumMap<>(Language.class);
        topic.getTitles().forEach(title -> titles
                .computeIfAbsent(title.language(), language -> new EnumMap<>(TitleTier.class))
                .put(title.tier(), title.title()));

        return new WorkshopTopicScreen(
                topic.getId(),
                names,
                descriptions,
                topic.getCategory(),
                topic.getBannerUrl(),
                topic.getPictogramUrl(),
                titles,
                topic.getStatus(),
                topic.isOfficial(),
                topic.isClosed(),
                topic.getClosedReason() == null ? null : topic.getClosedReason().closedReason(),
                role(topic, me),
                topic.actionsOf(by, frozen),
                frozen,
                new PlayableItem((int) questions.playable(id), TopicRules.STANDARD.playableQuestions()),
                new QuestionCountItem(questions.counted(id), standing.plan().getMaxQuestionsPerTopic()),
                todo(topic, me),
                by.staff() ? notices.received(id) : null,
                members(topic),
                tiers(),
                ownQuestions(topic, me));
    }

    public TeamScreen team(PlayerIdentifier me, TopicIdentifier id) {
        Topic topic = topics.workshop(id, me);
        boolean frozen = topic.frozen(topics.standing(topic));
        return new TeamScreen(topic.actionsOf(topics.requester(me), frozen), members(topic));
    }

    public TeamCandidatesScreen candidates(PlayerIdentifier me, TopicIdentifier id, String query) {
        Topic topic = topics.workshop(id, me);
        return new TeamCandidatesScreen(rows.of(players.startingWith(query, topic.team(), CANDIDATES).stream().map(Player::getId).toList()));
    }

    private CreationQuotaItem quota(PlayerIdentifier me) {
        CreatorStanding standing = topics.standing(me);
        TopicPlan plan = standing.plan();
        return new CreationQuotaItem(
                plan == TopicPlan.PREMIUM,
                standing.publishedTopics(),
                plan.getMaxPublishedTopics(),
                TopicPlan.PREMIUM.getMaxPublishedTopics(),
                plan.getMaxDraftTopics(),
                TopicPlan.PREMIUM.getMaxDraftTopics(),
                topics.mayDraft(me),
                plan.getMaxQuestionsPerTopic(),
                TopicRules.STANDARD.playableQuestions(),
                standing.overQuota());
    }

    private WorkshopTopicItem item(Topic topic, PlayerIdentifier me, Language language) {
        return new WorkshopTopicItem(
                TopicItem.of(topic, language),
                topic.getStatus(),
                role(topic, me),
                questions.counted(topic.getId()),
                todo(topic, me),
                creatorPseudonym(topic));
    }

    private @Nullable String creatorPseudonym(Topic topic) {
        return players.find(topic.getCreator().getId())
                .map(player -> player.getPseudonym().pseudonym())
                .orElse(null);
    }

    private @Nullable OwnQuestionsItem ownQuestions(Topic topic, PlayerIdentifier me) {
        if (topic.member(me).isEmpty()) {
            return null;
        }
        return new OwnQuestionsItem(
                questions.written(topic.getId(), me, QuestionStatus.PENDING),
                questions.written(topic.getId(), me, QuestionStatus.APPROVED),
                questions.written(topic.getId(), me, QuestionStatus.REJECTED));
    }

    /** Les questions à valider et les questions signalées ; zéro pour qui ne modère pas. */
    private int todo(Topic topic, PlayerIdentifier me) {
        if (!topic.managedBy(topics.requester(me))) {
            return 0;
        }
        return (int) questions.pending(topic.getId()) + reports.open(topic.getId()).size();
    }

    private static @Nullable TeamRole role(Topic topic, PlayerIdentifier player) {
        return topic.member(player).map(TopicMember::getRole).orElse(null);
    }

    /** Par rôle, créateur en tête, puis par pseudonyme ; un joueur sans profil est omis. */
    private List<TeamMemberItem> members(Topic topic) {
        Map<PlayerIdentifier, PlayerCard> byId = cardsOf(topic.team());
        return topic.getMembers().stream()
                .filter(member -> byId.containsKey(member.getPlayer().getId()))
                .map(member -> new TeamMemberItem(byId.get(member.getPlayer().getId()), member.getRole()))
                .sorted(Comparator.comparing(TeamMemberItem::role)
                        .thenComparing(member -> member.player().pseudonym(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Map<PlayerIdentifier, PlayerCard> cardsOf(List<PlayerIdentifier> ids) {
        Map<PlayerIdentifier, PlayerCard> byId = new HashMap<>();
        cards.cards(ids).forEach((player, card) -> byId.put(player, card.player()));
        return byId;
    }

    private Language language(PlayerIdentifier me) {
        return players.find(me).map(Player::getLanguage).orElse(Language.FR);
    }
}
