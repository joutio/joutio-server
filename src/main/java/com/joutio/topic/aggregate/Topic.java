package com.joutio.topic.aggregate;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.aggregate.Player;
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
import com.joutio.topic.event.TopicEvent.TopicMemberAdded;
import com.joutio.topic.event.TopicEvent.TopicMemberRemoved;
import com.joutio.topic.event.TopicEvent.TopicMemberRoleUpdated;
import com.joutio.topic.event.TopicEvent.TopicNameUpdated;
import com.joutio.topic.event.TopicEvent.TopicOfficialUpdated;
import com.joutio.topic.event.TopicEvent.TopicPictogramUpdated;
import com.joutio.topic.event.TopicEvent.TopicPublished;
import com.joutio.topic.event.TopicEvent.TopicReopened;
import com.joutio.topic.event.TopicEvent.TopicTitlesUpdated;
import com.joutio.topic.event.TopicEvent.TopicUnpublished;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.ClosureReason;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.SearchText;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicAction;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicDescription;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicPlan;
import com.joutio.topic.valueobject.TopicStatus;
import com.joutio.topic.valueobject.TopicTitle;
import com.joutio.topic.valueobject.UnpublicationReason;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/**
 * Un sujet de questions, rédigé par une équipe. Un brouillon peut n'avoir ni nom ni univers. Il se joue quand il est publié,
 * avec un nom (français ou anglais), un univers et au moins {@value #PLAYABLE} questions approuvées dans une même langue.
 * Son créateur et ses administrateurs Premium le gèrent ; son créateur n'a pas plus de brouillons et ne publie pas plus de
 * sujets que son plan n'en permet, et au-delà ses sujets publiés sont gelés.
 */
@Getter
public class Topic extends AbstractAggregateRoot<Topic> implements AggregateRoot<Topic, TopicIdentifier> {

    public static final int PLAYABLE = 7;

    private final TopicIdentifier id;
    private final Association<Player, PlayerIdentifier> creator;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, TopicName> names = new EnumMap<>(Language.class);
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, TopicDescription> descriptions = new EnumMap<>(Language.class);
    private final @ElementCollection Set<TopicTitle> titles = new HashSet<>();
    /** Les noms, comparables : la saisie libre les parcourt. */
    private String searchText;
    private @Enumerated(EnumType.STRING) @Nullable TopicCategory category;
    private @Nullable String bannerUrl;
    private @Nullable String pictogramUrl;
    private boolean official;
    private boolean closed;
    private @Nullable ClosureReason closedReason;
    private final @JoinColumn(name = "topic", nullable = false) @OrderBy("addedAt") List<TopicMember> members = new ArrayList<>();
    private Association<Player, PlayerIdentifier> updatedBy;
    private @Enumerated(EnumType.STRING) TopicStatus status = TopicStatus.DRAFT;
    /** Le nombre de parties terminées sur ce sujet. */
    private int plays;
    private final Instant createdAt;
    private Instant updatedAt;
    /** La dernière fois qu'il y a eu du nouveau à jouer : sa publication, ou un changement de ses questions approuvées. */
    private @Nullable Instant freshAt;
    private @Version Long version;

    public Topic(TopicIdentifier id, PlayerIdentifier creator, Map<Language, TopicName> names, @Nullable TopicCategory category, Instant now) {
        this.id = id;
        this.creator = Association.forId(creator);
        this.names.putAll(names);
        index();
        this.category = category;
        this.createdAt = now;
        this.updatedAt = now;
        this.updatedBy = this.creator;
        this.members.add(new TopicMember(creator, TeamRole.CREATOR, now));
        registerEvent(new TopicCreated(id, List.of(creator)));
    }

    /** Un sujet de départ : écrit par Joutio, complet dès sa création. */
    public Topic official(Map<Language, TopicDescription> descriptions, Set<TopicTitle> titles, @Nullable String bannerUrl, @Nullable String pictogramUrl) {
        this.descriptions.putAll(descriptions);
        this.titles.addAll(titles);
        this.bannerUrl = bannerUrl;
        this.pictogramUrl = pictogramUrl;
        this.official = true;
        return this;
    }

    /**
     * Un brouillon vide, officiel quand le staff le crée : un seul événement, {@code TopicCreated}. Hors staff, le
     * créateur n'en a pas plus que son plan n'en permet ; un sujet qui repasse en brouillon n'est jamais refusé.
     *
     * @param drafts les brouillons non officiels que le créateur a déjà
     */
    public Topic drafted(Requester by, long drafts) {
        if (by.staff()) {
            this.official = true;
            return this;
        }
        if (!mayDraft(by, drafts)) {
            throw new Problem(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "urn:joutio:topic:draftQuotaExceeded",
                    "The creator has reached the maximum number of drafts",
                    Map.of("limit", TopicPlan.of(by.premium()).getMaxDraftTopics(), "premiumLimit", TopicPlan.PREMIUM.getMaxDraftTopics()));
        }
        return this;
    }

    /** Le staff n'a pas de plafond ; les autres, les brouillons de leur plan. */
    public static boolean mayDraft(Requester by, long drafts) {
        return by.staff() || drafts < TopicPlan.of(by.premium()).getMaxDraftTopics();
    }

    /** Le nom d'une langue ne se retire pas, il se remplace : un sujet publié garde donc toujours un nom. */
    public Topic rename(Requester by, CreatorStanding standing, Language language, TopicName name, Instant now) {
        requireEditor(by, standing);
        if (name.equals(names.get(language))) {
            return this;
        }
        names.put(language, name);
        index();
        return changed(by, now, new TopicNameUpdated(id, team()));
    }

    /** {@code null} retire la description de la langue. */
    public Topic describe(Requester by, CreatorStanding standing, Language language, @Nullable TopicDescription description, Instant now) {
        requireEditor(by, standing);
        if (Objects.equals(description, descriptions.get(language))) {
            return this;
        }
        if (description == null) {
            descriptions.remove(language);
        } else {
            descriptions.put(language, description);
        }
        return changed(by, now, new TopicDescriptionUpdated(id, team()));
    }

    public Topic categorize(Requester by, CreatorStanding standing, TopicCategory next, Instant now) {
        requireEditor(by, standing);
        if (next == category) {
            return this;
        }
        category = next;
        return changed(by, now, new TopicCategoryUpdated(id, team()));
    }

    public Topic changeBanner(Requester by, CreatorStanding standing, @Nullable String url, Instant now) {
        requireEditor(by, standing);
        if (Objects.equals(url, bannerUrl)) {
            return this;
        }
        bannerUrl = url;
        return changed(by, now, new TopicBannerUpdated(id, team()));
    }

    public Topic changePictogram(Requester by, CreatorStanding standing, @Nullable String url, Instant now) {
        requireEditor(by, standing);
        if (Objects.equals(url, pictogramUrl)) {
            return this;
        }
        pictogramUrl = url;
        return changed(by, now, new TopicPictogramUpdated(id, team()));
    }

    /** Remplace les titres d'une langue ; un libellé vide est ignoré, et sans aucun libellé la langue est retirée. */
    public Topic retitle(Requester by, CreatorStanding standing, Language language, Map<TitleTier, String> labels, Instant now) {
        requireEditor(by, standing);
        Set<TopicTitle> next = labels.entrySet().stream()
                .filter(it -> !it.getValue().isBlank())
                .map(it -> new TopicTitle(language, it.getKey(), it.getValue()))
                .collect(Collectors.toSet());
        Set<TopicTitle> current = titles.stream().filter(it -> it.language() == language).collect(Collectors.toSet());
        if (next.equals(current)) {
            return this;
        }
        titles.removeAll(current);
        titles.addAll(next);
        return changed(by, now, new TopicTitlesUpdated(id, team()));
    }

    /**
     * Publie un brouillon.
     *
     * @param playable les questions approuvées de la langue la mieux couverte
     * @param counted les questions qui occupent une place dans le plafond du sujet
     */
    public Topic publish(Requester by, CreatorStanding standing, long playable, long counted, Instant now) {
        requireManager(by);
        if (status != TopicStatus.DRAFT) {
            throw notInDraft();
        }
        if (closed) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:closed", "This topic was closed by moderation and cannot be published");
        }
        if (names.isEmpty()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:nameRequired", "A topic needs a French or English name to be published");
        }
        if (category == null) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:categoryRequired", "A topic needs a category to be published");
        }
        if (playable < PLAYABLE) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:notEnough", "A topic needs " + PLAYABLE + " approved questions to be published",
                    Map.of("required", PLAYABLE, "actual", playable));
        }
        if (!by.staff() && !createdBy(system())) {
            requireRoomToPublish(standing, counted);
        }
        status = TopicStatus.PUBLISHED;
        freshAt = now;
        return changed(by, now, new TopicPublished(id, team()));
    }

    public Topic unpublish(Requester by, Instant now) {
        requireManager(by);
        if (!published()) {
            return this;
        }
        status = TopicStatus.DRAFT;
        return changed(by, now, new TopicUnpublished(id, team(), UnpublicationReason.AUTHOR_REQUEST, by.player(), now));
    }

    /** Un brouillon seulement, par son créateur ou le staff. */
    public Topic delete(Requester by) {
        if (!by.staff() && !createdBy(by.player())) {
            throw notOwner();
        }
        if (status != TopicStatus.DRAFT) {
            throw notInDraft();
        }
        return erase();
    }

    /** Le sujet part avec le compte de son créateur, quel que soit son statut. */
    public Topic erase() {
        registerEvent(new TopicDeleted(id, team()));
        return this;
    }

    public Topic addMember(Requester by, PlayerIdentifier player, TeamRole role, boolean memberPremium, Instant now) {
        requireManager(by);
        if (!by.staff() && !by.premium()) {
            throw premiumRequired("Adding a member needs Premium");
        }
        requireAssignable(role, memberPremium);
        if (member(player).isPresent()) {
            return this;
        }
        members.add(new TopicMember(player, role, now));
        return changed(by, now, new TopicMemberAdded(id, team(), player, role, by.player(), now));
    }

    /** Le service donne ce que le sujet ne peut pas savoir : le demandeur est-il staff, le membre est-il Premium. */
    public Topic changeRole(Requester by, PlayerIdentifier player, TeamRole role, boolean memberPremium, Instant now) {
        requireManager(by);
        TopicMember found = member(player)
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:topic:memberNotFound", "Not a member"));
        if (found.getRole() == TeamRole.CREATOR || found.getRole() == role) {
            return this;
        }
        requireAssignable(role, memberPremium);
        found.become(role);
        return changed(by, now, new TopicMemberRoleUpdated(id, team(), player, role));
    }

    public Topic removeMember(Requester by, PlayerIdentifier player, Instant now) {
        requireManager(by);
        if (createdBy(player)) {
            throw notOwner();
        }
        return member(player).map(found -> {
            members.remove(found);
            return changed(by, now, new TopicMemberRemoved(id, team(), player));
        }).orElse(this);
    }

    /** Un membre quitte l'équipe de lui-même ; le créateur ne quitte pas son sujet. Ses questions restent. */
    public Topic quit(Requester by, Instant now) {
        if (createdBy(by.player())) {
            throw notOwner();
        }
        return leave(by.player(), now);
    }

    /** Un membre quitte l'équipe, de lui-même ou parce que son compte est supprimé. */
    public Topic leave(PlayerIdentifier player, Instant now) {
        member(player).filter(it -> it.getRole() != TeamRole.CREATOR).ifPresent(found -> {
            members.remove(found);
            updatedAt = now;
            registerEvent(new TopicMemberRemoved(id, team(), player));
        });
        return this;
    }

    /** Le staff remet en brouillon et bloque la publication jusqu'à la réouverture. */
    public Topic close(Requester by, ClosureReason reason, Instant now) {
        requireStaff(by);
        if (closed) {
            return this;
        }
        closed = true;
        closedReason = reason;
        status = TopicStatus.DRAFT;
        return changed(by, now, new TopicClosed(id, team()));
    }

    public Topic reopen(Requester by, Instant now) {
        requireStaff(by);
        if (!closed) {
            return this;
        }
        closed = false;
        closedReason = null;
        return changed(by, now, new TopicReopened(id, team()));
    }

    public Topic markOfficial(Requester by, boolean next, Instant now) {
        requireStaff(by);
        if (next == official) {
            return this;
        }
        official = next;
        return changed(by, now, new TopicOfficialUpdated(id, team()));
    }

    /** Un créateur gratuit au-delà du plafond ne modifie plus ses sujets publiés ; rien n'est dépublié d'office. */
    public boolean frozen(CreatorStanding standing) {
        return published() && !createdBy(system()) && standing.overQuota();
    }

    /** Ce que ce joueur peut faire du sujet ; ce que seule l'action peut juger (questions, plafonds, Premium du membre) n'y est pas. */
    public Set<TopicAction> actionsOf(Requester by, boolean frozen) {
        boolean locked = frozen && !by.staff();
        Set<TopicAction> actions = EnumSet.noneOf(TopicAction.class);
        if (managedBy(by)) {
            actions.add(TopicAction.MODERATE);
            actions.add(TopicAction.MANAGE_TEAM);
            if (by.staff() || by.premium()) {
                actions.add(TopicAction.ADD_MEMBERS);
            }
            if (!locked) {
                actions.add(TopicAction.EDIT);
            }
            if (status == TopicStatus.DRAFT && !closed) {
                actions.add(TopicAction.PUBLISH);
            }
            if (published()) {
                actions.add(TopicAction.UNPUBLISH);
            }
        }
        if (status == TopicStatus.DRAFT && (by.staff() || createdBy(by.player()))) {
            actions.add(TopicAction.DELETE);
        }
        if (readableBy(by) && !locked) {
            actions.add(TopicAction.ADD_QUESTION);
        }
        if (member(by.player()).isPresent() && !createdBy(by.player())) {
            actions.add(TopicAction.LEAVE);
        }
        if (by.staff()) {
            actions.add(closed ? TopicAction.REOPEN : TopicAction.CLOSE);
            actions.add(official ? TopicAction.UNMARK_OFFICIAL : TopicAction.MARK_OFFICIAL);
        }
        return actions;
    }

    /** L'atelier du sujet est ouvert à son équipe et au staff. */
    public boolean readableBy(Requester by) {
        return by.staff() || member(by.player()).isPresent();
    }

    public void requireReadable(Requester by) {
        if (!readableBy(by)) {
            throw notOwner();
        }
    }

    public Optional<TopicMember> member(PlayerIdentifier player) {
        return members.stream().filter(it -> it.getPlayer().pointsTo(player)).findFirst();
    }

    public List<PlayerIdentifier> team() {
        return members.stream().map(it -> it.getPlayer().getId()).toList();
    }

    /** Du nouveau à jouer, ou du moins : le nombre de questions approuvées a changé. */
    public Topic refreshed(Instant now) {
        freshAt = now;
        return this;
    }

    /**
     * Un sujet publié garde toujours de quoi jouer : sous le minimum, il repasse en brouillon, sans demandeur.
     *
     * @param playable les questions approuvées de la langue la mieux couverte
     */
    public Topic keepPlayable(long playable, UnpublicationReason reason, Instant now) {
        if (published() && playable < PLAYABLE) {
            status = TopicStatus.DRAFT;
            updatedAt = now;
            registerEvent(new TopicUnpublished(id, team(), reason, null, now));
        }
        return this;
    }

    /** Hors staff, rien ne se modifie dans un sujet publié gelé. */
    public void requireUnfrozen(Requester by, CreatorStanding standing) {
        if (!by.staff() && frozen(standing)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:overQuota",
                    "The creator exceeds the free published topics limit: unpublish topics or renew Premium to edit",
                    Map.of("limit", TopicPlan.FREE.getMaxPublishedTopics(),
                            "premiumLimit", TopicPlan.PREMIUM.getMaxPublishedTopics(),
                            "published", standing.publishedTopics()));
        }
    }

    /**
     * Une question de plus : un sujet non gelé et une place dans le plafond de son créateur.
     *
     * @param counted les questions qui occupent déjà une place
     */
    public void requireRoomForAQuestion(Requester by, CreatorStanding standing, long counted) {
        requireUnfrozen(by, standing);
        int limit = standing.plan().getMaxQuestionsPerTopic();
        if (!by.staff() && !createdBy(system()) && counted >= limit) {
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:question:quotaExceeded", "The topic has reached the maximum number of questions",
                    Map.of("limit", limit, "premiumLimit", TopicPlan.PREMIUM.getMaxQuestionsPerTopic()));
        }
    }

    private void index() {
        searchText = names.values().stream().map(it -> SearchText.of(it.name())).collect(Collectors.joining(" "));
    }

    public Topic played() {
        plays++;
        return this;
    }

    public boolean published() {
        return status == TopicStatus.PUBLISHED;
    }

    /** Le nom dans la langue, sinon en français, sinon dans l'autre ; un brouillon sans nom en reçoit un par défaut. */
    public String name(Language language) {
        return nameIn(names, language);
    }

    public static String nameIn(Map<Language, TopicName> names, Language language) {
        return Stream.of(language, Language.FR, Language.EN)
                .filter(names::containsKey)
                .map(it -> names.get(it).name())
                .findFirst()
                .orElse(language == Language.FR ? "Sujet sans nom" : "Untitled topic");
    }

    /** Le titre d'un palier dans la langue, sinon en français, sinon aucun. */
    public @Nullable String title(TitleTier tier, Language language) {
        return titleIn(titles, tier, language);
    }

    public static @Nullable String titleIn(Set<TopicTitle> titles, TitleTier tier, Language language) {
        return Stream.of(language, Language.FR)
                .flatMap(it -> titles.stream().filter(title -> title.language() == it && title.tier() == tier))
                .map(TopicTitle::title).findFirst().orElse(null);
    }

    private boolean createdBy(PlayerIdentifier player) {
        return creator.pointsTo(player);
    }

    /** Le créateur, les administrateurs Premium et le staff gèrent le sujet et ses questions. */
    public boolean managedBy(Requester by) {
        return by.staff() || member(by.player())
                .filter(it -> it.getRole() == TeamRole.CREATOR || it.getRole() == TeamRole.ADMIN && by.premium())
                .isPresent();
    }

    private void requireManager(Requester by) {
        if (!managedBy(by)) {
            throw notOwner();
        }
    }

    private void requireEditor(Requester by, CreatorStanding standing) {
        requireManager(by);
        requireUnfrozen(by, standing);
    }

    private void requireStaff(Requester by) {
        if (!by.staff()) {
            throw notOwner();
        }
    }

    private void requireRoomToPublish(CreatorStanding standing, long counted) {
        TopicPlan plan = standing.plan();
        if (standing.publishedTopics() >= plan.getMaxPublishedTopics()) {
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:topic:quotaExceeded", "The creator has reached the maximum number of published topics",
                    Map.of("limit", plan.getMaxPublishedTopics(), "premiumLimit", TopicPlan.PREMIUM.getMaxPublishedTopics()));
        }
        if (counted > plan.getMaxQuestionsPerTopic()) {
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:question:quotaExceeded", "The topic has too many questions for the creator's plan",
                    Map.of("limit", plan.getMaxQuestionsPerTopic(), "premiumLimit", TopicPlan.PREMIUM.getMaxQuestionsPerTopic()));
        }
    }

    private void requireAssignable(TeamRole role, boolean memberPremium) {
        if (role == TeamRole.CREATOR) {
            throw notOwner();
        }
        if (role == TeamRole.ADMIN && !memberPremium) {
            throw premiumRequired("An administrator needs Premium");
        }
    }

    private Topic changed(Requester by, Instant now, Object event) {
        updatedBy = Association.forId(by.player());
        updatedAt = now;
        registerEvent(event);
        return this;
    }

    private static PlayerIdentifier system() {
        return new PlayerIdentifier(AccountIdentifier.SYSTEM.id());
    }

    private static Problem notOwner() {
        return new Problem(HttpStatus.FORBIDDEN, "urn:joutio:topic:notOwner", "The player's role in the topic team does not allow this action");
    }

    private static Problem notInDraft() {
        return new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:notInDraft", "The topic must be a draft");
    }

    private static Problem premiumRequired(String detail) {
        return new Problem(HttpStatus.FORBIDDEN, "urn:joutio:authorization:premiumRequired", detail);
    }
}
