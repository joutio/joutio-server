package com.joutio.topic.aggregate;

import com.joutio.identity.identifier.AccountIdentifier;
import static com.joutio.topic.TopicFixtures.topic;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.entity.TopicMember;
import com.joutio.topic.event.TopicEvent.TopicBannerUpdated;
import com.joutio.topic.event.TopicEvent.TopicCategoryUpdated;
import com.joutio.topic.event.TopicEvent.TopicClosed;
import com.joutio.topic.event.TopicEvent.TopicCreated;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.event.TopicEvent.TopicDescriptionUpdated;
import com.joutio.topic.event.TopicEvent.TopicNameUpdated;
import com.joutio.topic.event.TopicEvent.TopicOfficialUpdated;
import com.joutio.topic.event.TopicEvent.TopicPictogramUpdated;
import com.joutio.topic.event.TopicEvent.TopicPublished;
import com.joutio.topic.event.TopicEvent.TopicUnpublished;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.ClosureReason;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicDescription;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicPlan;
import com.joutio.topic.valueobject.TopicStatus;
import com.joutio.topic.valueobject.TopicTitle;
import com.joutio.topic.valueobject.UnpublicationReason;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TopicTests {

    static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    static void refused(String type, ThrowingCallable change) {
        assertThatThrownBy(change).isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:" + type));
    }

    @Test
    void aTopicNeedsSevenApprovedQuestionsToBePublished() {
        Topic topic = topic();
        refused("question:notEnough", () -> publish(topic, owner(topic), 0, 6));
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DRAFT);
        assertThat(publish(topic, owner(topic), 0, 7).published()).isTrue();
        assertThat(topic.getFreshAt()).isEqualTo(NOW);
    }

    static final PlayerIdentifier STRANGER = new PlayerIdentifier(UUID.randomUUID());
    static final CreatorStanding FREE = new CreatorStanding(TopicPlan.FREE, 0);

    static Requester owner(Topic topic) {
        return new Requester(topic.getCreator().getId(), false, false);
    }

    static Requester premiumOwner(Topic topic) {
        return new Requester(topic.getCreator().getId(), false, true);
    }

    static Requester stranger() {
        return new Requester(STRANGER, false, true);
    }

    static Requester staff() {
        return new Requester(new PlayerIdentifier(UUID.randomUUID()), true, false);
    }

    static Topic publish(Topic topic, Requester by, long published, long playable) {
        return topic.publish(by, new CreatorStanding(by.premium() ? TopicPlan.PREMIUM : TopicPlan.FREE, published), playable, playable, NOW);
    }

    static Topic published() {
        Topic topic = topic();
        return publish(topic, owner(topic), 0, 7);
    }

    /** Les événements enregistrés depuis la création. */
    static List<Object> events(Topic topic) {
        return List.copyOf((Collection<?>) ReflectionTestUtils.invokeMethod(topic, "domainEvents")).stream()
                .map(Object.class::cast).filter(it -> !(it instanceof TopicCreated)).toList();
    }

    @Test
    void anyPlayerCreatesADraftAndJoinsItsTeam() {
        Topic topic = topic();
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DRAFT);
        assertThat(topic.team()).containsExactly(topic.getCreator().getId());
        assertThat(topic.member(topic.getCreator().getId())).get().extracting(TopicMember::getRole).isEqualTo(TeamRole.CREATOR);
    }

    @Test
    void onlyAManagerRenamesATopic() {
        Topic topic = topic();
        refused("topic:notOwner", () -> topic.rename(stranger(), FREE, Language.FR, new TopicName("Géo"), NOW));
        topic.rename(owner(topic), FREE, Language.EN, new TopicName("History"), NOW);
        assertThat(topic.name(Language.EN)).isEqualTo("History");
        assertThat(topic.getUpdatedBy().getId()).isEqualTo(topic.getCreator().getId());
        assertThat(events(topic)).singleElement().isInstanceOf(TopicNameUpdated.class);
    }

    @Test
    void anIdenticalChangeHasNoEffect() {
        Topic topic = topic();
        Requester by = owner(topic);
        topic.rename(by, FREE, Language.FR, new TopicName("Histoire"), NOW);
        topic.describe(by, FREE, Language.FR, null, NOW);
        topic.categorize(by, FREE, TopicCategory.HISTORY, NOW);
        topic.changeBanner(by, FREE, null, NOW);
        topic.changePictogram(by, FREE, null, NOW);
        topic.retitle(by, FREE, Language.FR, Map.of(), NOW);
        topic.unpublish(by, NOW);
        assertThat(events(topic)).isEmpty();
    }

    @Test
    void aManagerWritesTheDescriptionTheCategoryAndTheImages() {
        Topic topic = topic();
        Requester by = owner(topic);
        topic.describe(by, FREE, Language.FR, new TopicDescription("Le passé"), NOW);
        topic.categorize(by, FREE, TopicCategory.GENERAL, NOW);
        topic.changeBanner(by, FREE, "http://banner", NOW);
        topic.changePictogram(by, FREE, "http://picto", NOW);
        assertThat(topic.getDescriptions().get(Language.FR).description()).isEqualTo("Le passé");
        topic.describe(by, FREE, Language.FR, null, NOW);
        assertThat(topic.getDescriptions()).isEmpty();
        assertThat(topic.getBannerUrl()).isEqualTo("http://banner");
        assertThat(events(topic)).extracting(Object::getClass).containsExactly(TopicDescriptionUpdated.class, TopicCategoryUpdated.class,
                TopicBannerUpdated.class, TopicPictogramUpdated.class, TopicDescriptionUpdated.class);
        refused("topic:notOwner", () -> topic.changeBanner(stranger(), FREE, null, NOW));
    }

    @Test
    void theTitlesOfALanguageArePartialAndAnEmptySetRemovesIt() {
        Topic topic = topic();
        topic.retitle(owner(topic), FREE, Language.FR, Map.of(TitleTier.OR, " Maréchal ", TitleTier.FER, " "), NOW);
        assertThat(topic.getTitles()).containsExactly(new TopicTitle(Language.FR, TitleTier.OR, "Maréchal"));
        refused("topic:invalidTitles", () -> topic.retitle(owner(topic), FREE, Language.FR, Map.of(TitleTier.OR, "x".repeat(41)), NOW));
        topic.retitle(owner(topic), FREE, Language.FR, Map.of(TitleTier.OR, ""), NOW);
        assertThat(topic.getTitles()).isEmpty();
        assertThat(events(topic)).hasSize(2);
    }

    @Test
    void onlyAManagerPublishesADraft() {
        Topic topic = topic();
        refused("topic:notOwner", () -> publish(topic, stranger(), 0, 7));
        publish(topic, owner(topic), 0, 7);
        refused("topic:notInDraft", () -> publish(topic, owner(topic), 1, 7));
    }

    @Test
    void theFreePlanPublishesOneTopicAndPremiumTen() {
        Topic topic = topic();
        refused("topic:quotaExceeded", () -> publish(topic, owner(topic), 1, 7));
        refused("topic:quotaExceeded", () -> publish(topic, premiumOwner(topic), 10, 7));
        assertThat(publish(topic, premiumOwner(topic), 9, 7).published()).isTrue();
    }

    @Test
    void aTopicOverItsQuestionLimitIsNotPublished() {
        Topic topic = topic();
        refused("question:quotaExceeded", () -> publish(topic, owner(topic), 0, 31));
    }

    @Test
    void theStaffAndTheSystemAccountIgnoreThePlan() {
        assertThat(publish(topic(), staff(), 5, 40).published()).isTrue();
        PlayerIdentifier system = new PlayerIdentifier(AccountIdentifier.SYSTEM.id());
        Topic official = new Topic(new TopicIdentifier(UUID.randomUUID()), system, Map.of(Language.FR, new TopicName("Officiel")),
                TopicCategory.GENERAL, NOW);
        publish(official, new Requester(system, false, false), 40, 200);
        assertThat(official.published()).isTrue();
        assertThat(official.frozen(new CreatorStanding(TopicPlan.FREE, 40))).isFalse();
    }

    @Test
    void unpublishingIsAskedByAManager() {
        Topic topic = published();
        refused("topic:notOwner", () -> topic.unpublish(stranger(), NOW));
        topic.unpublish(owner(topic), NOW);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DRAFT);
        assertThat(events(topic)).last().isEqualTo(new TopicUnpublished(topic.getId(), topic.team(), UnpublicationReason.AUTHOR_REQUEST,
                topic.getCreator().getId(), NOW));
    }

    @Test
    void onlyTheCreatorOrTheStaffDeletesADraft() {
        Topic topic = topic();
        PlayerIdentifier admin = new PlayerIdentifier(UUID.randomUUID());
        topic.addMember(premiumOwner(topic), admin, TeamRole.ADMIN, true, NOW);
        refused("topic:notOwner", () -> topic.delete(new Requester(admin, false, true)));
        topic.delete(owner(topic));
        topic().delete(staff());
        assertThat(events(topic)).last().isInstanceOf(TopicDeleted.class);
        Topic published = published();
        refused("topic:notInDraft", () -> published.delete(owner(published)));
    }

    @Test
    void aFreeCreatorOverTheLimitCannotEditThePublishedTopics() {
        Topic topic = published();
        CreatorStanding over = new CreatorStanding(TopicPlan.FREE, 2);
        assertThat(topic.frozen(over)).isTrue();
        refused("topic:overQuota", () -> topic.rename(owner(topic), over, Language.FR, new TopicName("Géo"), NOW));
        topic.rename(staff(), over, Language.FR, new TopicName("Géo"), NOW);
        assertThat(topic.frozen(new CreatorStanding(TopicPlan.PREMIUM, 2))).isFalse();
        assertThat(topic.frozen(new CreatorStanding(TopicPlan.FREE, 1))).isFalse();
        assertThat(topic().frozen(over)).isFalse();
        topic.unpublish(owner(topic), NOW);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DRAFT);
    }

    @Test
    void onlyTheStaffClosesAndReopensATopic() {
        Topic topic = published();
        ClosureReason reason = new ClosureReason("Contenu illicite");
        refused("topic:notOwner", () -> topic.close(premiumOwner(topic), reason, NOW));
        topic.close(staff(), reason, NOW);
        topic.close(staff(), reason, NOW);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DRAFT);
        assertThat(topic.getClosedReason()).isEqualTo(reason);
        assertThat(events(topic)).extracting(Object::getClass).containsExactly(TopicPublished.class, TopicClosed.class);
        refused("topic:closed", () -> publish(topic, owner(topic), 0, 7));
        refused("topic:notOwner", () -> topic.reopen(owner(topic), NOW));
        topic.reopen(staff(), NOW);
        topic.reopen(staff(), NOW);
        assertThat(topic.isClosed()).isFalse();
        assertThat(topic.getClosedReason()).isNull();
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DRAFT);
        assertThat(events(topic)).hasSize(3);
    }

    @Test
    void onlyTheStaffMarksATopicOfficial() {
        Topic topic = topic();
        refused("topic:notOwner", () -> topic.markOfficial(owner(topic), true, NOW));
        topic.markOfficial(staff(), true, NOW);
        topic.markOfficial(staff(), true, NOW);
        assertThat(topic.isOfficial()).isTrue();
        assertThat(events(topic)).singleElement().isInstanceOf(TopicOfficialUpdated.class);
    }

    @Test
    void publicationNeedsAFrenchOrEnglishNameAndACategory() {
        PlayerIdentifier creator = new PlayerIdentifier(UUID.randomUUID());
        Topic unnamed = new Topic(new TopicIdentifier(UUID.randomUUID()), creator, Map.of(), TopicCategory.HISTORY, NOW);
        assertThat(unnamed.name(Language.FR)).isEqualTo("Sujet sans nom");
        assertThat(unnamed.name(Language.EN)).isEqualTo("Untitled topic");
        refused("topic:nameRequired", () -> publish(unnamed, owner(unnamed), 40, 7));
        Topic uncategorized = new Topic(new TopicIdentifier(UUID.randomUUID()), creator, Map.of(Language.EN, new TopicName("History")), null, NOW);
        refused("topic:categoryRequired", () -> publish(uncategorized, owner(uncategorized), 40, 7));
        Topic english = new Topic(new TopicIdentifier(UUID.randomUUID()), creator, Map.of(Language.EN, new TopicName("History")), TopicCategory.HISTORY, NOW);
        english.publish(owner(english), new CreatorStanding(TopicPlan.FREE, 0), 7, 7, NOW);
        assertThat(english.published()).isTrue();
        assertThat(english.name(Language.FR)).isEqualTo("History");
    }

    @Test
    void aTopicSpeaksFrenchWhenTheLanguageIsMissing() {
        Topic topic = topic().official(Map.of(), Set.of(new TopicTitle(Language.FR, TitleTier.OR, "Maréchal")), null, null);
        assertThat(topic.name(Language.EN)).isEqualTo("Histoire");
        assertThat(topic.title(TitleTier.OR, Language.EN)).isEqualTo("Maréchal");
        assertThat(topic.title(TitleTier.FER, Language.EN)).isNull();
    }

    @Test
    void theValuesOfATopicAreTrimmedAndBounded() {
        assertThat(new TopicName(" Histoire ").name()).isEqualTo("Histoire");
        refused("topic:nameEmpty", () -> new TopicName(" "));
        refused("topic:nameTooLong", () -> new TopicName("x".repeat(256)));
        refused("topic:descriptionEmpty", () -> new TopicDescription(" "));
        refused("topic:descriptionTooLong", () -> new TopicDescription("x".repeat(501)));
        assertThat(new TopicTitle(Language.FR, TitleTier.OR, " Maréchal ").title()).isEqualTo("Maréchal");
        refused("topic:invalidTitles", () -> new TopicTitle(Language.FR, TitleTier.OR, " "));
        refused("topic:invalidTitles", () -> new TopicTitle(Language.FR, TitleTier.OR, "x".repeat(41)));
    }

    @Test
    void thereAreSeventeenCategories() {
        assertThat(TopicCategory.values()).hasSize(17);
    }
}
