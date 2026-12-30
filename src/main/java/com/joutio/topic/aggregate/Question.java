package com.joutio.topic.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.event.QuestionEvent;
import com.joutio.topic.event.QuestionEvent.QuestionApproved;
import com.joutio.topic.event.QuestionEvent.QuestionArchived;
import com.joutio.topic.event.QuestionEvent.QuestionContentUpdated;
import com.joutio.topic.event.QuestionEvent.QuestionCorrectAnswerUpdated;
import com.joutio.topic.event.QuestionEvent.QuestionCreated;
import com.joutio.topic.event.QuestionEvent.QuestionDeleted;
import com.joutio.topic.event.QuestionEvent.QuestionDifficultyUpdated;
import com.joutio.topic.event.QuestionEvent.QuestionImageUpdated;
import com.joutio.topic.event.QuestionEvent.QuestionReinstated;
import com.joutio.topic.event.QuestionEvent.QuestionRejected;
import com.joutio.topic.event.QuestionEvent.QuestionRestored;
import com.joutio.topic.event.QuestionEvent.QuestionResubmitted;
import com.joutio.topic.event.QuestionEvent.QuestionSuspended;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.QuestionAction;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.SearchText;
import com.joutio.topic.valueobject.SuspensionReason;
import com.joutio.topic.valueobject.Wording;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/**
 * Une question d'un sujet, dans une ou deux langues. Un membre la propose, un gestionnaire la publie ; son auteur ne la
 * touche que tant qu'elle attend ou qu'elle est rejetée. Seule une question approuvée se joue, et sa difficulté vient des
 * réponses des joueurs.
 */
@Getter
public class Question extends AbstractAggregateRoot<Question> implements AggregateRoot<Question, QuestionIdentifier> {

    /** En dessous, l'échantillon est trop petit pour juger de la difficulté. */
    private static final int ENOUGH_ANSWERS = 10;

    private final QuestionIdentifier id;
    private final Association<Topic, TopicIdentifier> topic;
    private final Association<Player, PlayerIdentifier> creator;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "language") Map<Language, Wording> wordings;
    private @Enumerated(EnumType.STRING) Choice correct;
    private @Nullable String imageUrl;
    private @Enumerated(EnumType.STRING) QuestionStatus status = QuestionStatus.PENDING;
    private @Nullable @Enumerated(EnumType.STRING) Difficulty difficulty;
    private int answers;
    private int correctAnswers;
    private @Nullable String rejectionReason;
    private @Nullable @Enumerated(EnumType.STRING) SuspensionReason suspensionReason;
    private @Nullable String suspensionNote;
    private @Nullable Instant suspendedAt;
    private @Nullable Association<Player, PlayerIdentifier> suspendedBy;
    private @Nullable Instant reinstatedAt;
    private @Nullable Instant restoredAt;
    private @Nullable String archiveNote;
    private @Nullable Instant archivedAt;
    private @Nullable Association<Player, PlayerIdentifier> archivedBy;
    private int openReports;
    /** La révision du dernier comptage de signalements reçu. */
    private long reportsRevision;
    /** Les énoncés, comparables : la saisie libre les parcourt. */
    private String searchText;
    /** L'énoncé français comparable : la clé du tri alphabétique. */
    private @Nullable String textFr;
    private boolean translated;
    private final Instant createdAt;
    private Instant updatedAt;
    private Association<Player, PlayerIdentifier> updatedBy;
    private @Version Long version;

    public Question(QuestionIdentifier id, TopicIdentifier topic, PlayerIdentifier creator, Map<Language, Wording> wordings, Choice correct,
                    @Nullable String imageUrl, Instant now) {
        this.id = id;
        this.topic = Association.forId(topic);
        this.creator = Association.forId(creator);
        this.wordings = new EnumMap<>(wordings);
        this.correct = correct;
        this.imageUrl = imageUrl;
        this.createdAt = now;
        this.updatedAt = now;
        this.updatedBy = this.creator;
        index();
    }

    /** Une question écrite par Joutio : publiée d'emblée, sans événement. */
    public Question approve(Instant now) {
        status = QuestionStatus.APPROVED;
        updatedAt = now;
        return this;
    }

    /** La proposition d'un membre de l'équipe, qui occupe une place du sujet. */
    public Question submit(Requester by, Topic topic, CreatorStanding standing, long counted) {
        if (!topic.readableBy(by)) {
            throw notOwner();
        }
        topic.requireRoomForAQuestion(by, standing, counted);
        registerEvent(new QuestionCreated(id, this.topic.getId()));
        return this;
    }

    /** Remplace l'énoncé et les réponses d'une langue, ou l'ajoute. */
    public Question reword(Requester by, Topic topic, CreatorStanding standing, Language language, Wording wording, Instant now) {
        requireEditor(by, topic);
        topic.requireUnfrozen(by, standing);
        if (wording.equals(wordings.get(language))) {
            return this;
        }
        wordings.put(language, wording);
        index();
        return changed(by, now, new QuestionContentUpdated(id, this.topic.getId()));
    }

    public Question correct(Requester by, Topic topic, CreatorStanding standing, Choice next, Instant now) {
        requireEditor(by, topic);
        topic.requireUnfrozen(by, standing);
        if (next == correct) {
            return this;
        }
        correct = next;
        return changed(by, now, new QuestionCorrectAnswerUpdated(id, this.topic.getId()));
    }

    /** {@code null} retire l'image. */
    public Question illustrate(Requester by, Topic topic, CreatorStanding standing, @Nullable String url, Instant now) {
        requireEditor(by, topic);
        topic.requireUnfrozen(by, standing);
        if (Objects.equals(url, imageUrl)) {
            return this;
        }
        imageUrl = url;
        return changed(by, now, new QuestionImageUpdated(id, this.topic.getId()));
    }

    public Question approve(Requester by, Topic topic, Instant now) {
        requireManager(by, topic);
        if (status == QuestionStatus.ARCHIVED) {
            throw notFound();
        }
        if (status == QuestionStatus.APPROVED) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:alreadyApproved", "This question is already approved");
        }
        leaveStatus();
        status = QuestionStatus.APPROVED;
        return changed(by, now, new QuestionApproved(id, this.topic.getId()));
    }

    public Question reject(Requester by, Topic topic, String reason, Instant now) {
        requireManager(by, topic);
        if (status == QuestionStatus.REJECTED) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:alreadyRejected", "This question is already rejected");
        }
        boolean approved = status == QuestionStatus.APPROVED;
        leaveStatus();
        status = QuestionStatus.REJECTED;
        rejectionReason = reason;
        return changed(by, now, new QuestionRejected(id, this.topic.getId(), approved));
    }

    /** Une question rejetée repart en attente, et reprend une place. */
    public Question resubmit(Requester by, Topic topic, CreatorStanding standing, long counted, Instant now) {
        requireEditor(by, topic);
        if (status != QuestionStatus.REJECTED) {
            return this;
        }
        topic.requireRoomForAQuestion(by, standing, counted);
        leaveStatus();
        status = QuestionStatus.PENDING;
        return changed(by, now, new QuestionResubmitted(id, this.topic.getId()));
    }

    public Question suspend(Requester by, SuspensionReason reason, @Nullable String note, Instant now) {
        if (!by.staff()) {
            throw notOwner();
        }
        if (status != QuestionStatus.APPROVED) {
            return this;
        }
        status = QuestionStatus.SUSPENDED;
        suspensionReason = reason;
        suspensionNote = note;
        suspendedAt = now;
        suspendedBy = Association.forId(by.player());
        return changed(by, now, new QuestionSuspended(id, topic.getId()));
    }

    /** Deux comptages peuvent arriver dans le désordre : le plus récent gagne. */
    public Question countReports(int open, long revision) {
        if (revision > reportsRevision) {
            openReports = open;
            reportsRevision = revision;
        }
        return this;
    }

    /**
     * Trop de joueurs la signalent : elle sort du jeu, sauf si elle a été réactivée ou restaurée depuis le dernier
     * signalement compté.
     */
    public Question suspendReported(PlayerIdentifier system, String note, Instant reportedAt, Instant now) {
        if (status != QuestionStatus.APPROVED || !reportedAt.isAfter(countedFrom())) {
            return this;
        }
        status = QuestionStatus.SUSPENDED;
        suspensionReason = SuspensionReason.AUTO_REPORT_THRESHOLD;
        suspensionNote = note;
        suspendedAt = now;
        suspendedBy = Association.forId(system);
        updatedBy = suspendedBy;
        updatedAt = now;
        registerEvent(new QuestionSuspended(id, topic.getId()));
        return this;
    }

    /** Les signalements plus anciens que la dernière réactivation ou restauration ne comptent plus. */
    public Instant countedFrom() {
        Instant reinstated = reinstatedAt == null ? Instant.EPOCH : reinstatedAt;
        Instant restored = restoredAt == null ? Instant.EPOCH : restoredAt;
        return reinstated.isAfter(restored) ? reinstated : restored;
    }

    public Question reinstate(Requester by, Topic topic, Instant now) {
        requireManager(by, topic);
        if (status != QuestionStatus.SUSPENDED) {
            return this;
        }
        leaveStatus();
        status = QuestionStatus.APPROVED;
        reinstatedAt = now;
        return changed(by, now, new QuestionReinstated(id, this.topic.getId()));
    }

    public Question archive(Requester by, Topic topic, @Nullable String note, Instant now) {
        requireEditor(by, topic);
        if (status == QuestionStatus.ARCHIVED) {
            return this;
        }
        boolean approved = status == QuestionStatus.APPROVED;
        leaveStatus();
        status = QuestionStatus.ARCHIVED;
        archiveNote = note;
        archivedAt = now;
        archivedBy = Association.forId(by.player());
        return changed(by, now, new QuestionArchived(id, this.topic.getId(), approved));
    }

    /** Une question archivée repart en attente, et reprend une place. */
    public Question restore(Requester by, Topic topic, CreatorStanding standing, long counted, Instant now) {
        requireManager(by, topic);
        if (status != QuestionStatus.ARCHIVED) {
            return this;
        }
        topic.requireRoomForAQuestion(by, standing, counted);
        leaveStatus();
        status = QuestionStatus.PENDING;
        restoredAt = now;
        return changed(by, now, new QuestionRestored(id, this.topic.getId()));
    }

    public Question delete(Requester by, Topic topic) {
        requireEditor(by, topic);
        return erase();
    }

    /** Effacée sans demandeur : le compte de son auteur est supprimé. */
    public Question erase() {
        registerEvent(new QuestionDeleted(id, topic.getId(), status == QuestionStatus.APPROVED));
        return this;
    }

    /** La fiche d'une question est ouverte à son auteur, tant qu'il est de l'équipe, et à qui gère le sujet. */
    public void requireReadable(Requester by, Topic topic) {
        if (!topic.managedBy(by) && !(topic.readableBy(by) && creator.pointsTo(by.player()))) {
            throw notOwner();
        }
    }

    /** Ce que ce lecteur peut faire de la question ; les plafonds d'un retour en attente sont jugés à l'action. */
    public Set<QuestionAction> actionsOf(Requester by, Topic topic, boolean frozen) {
        Set<QuestionAction> actions = EnumSet.noneOf(QuestionAction.class);
        if (editableBy(by, topic)) {
            if (!frozen || by.staff()) {
                actions.add(QuestionAction.EDIT);
            }
            if (status == QuestionStatus.REJECTED) {
                actions.add(QuestionAction.RESUBMIT);
            }
            if (status != QuestionStatus.ARCHIVED) {
                actions.add(QuestionAction.ARCHIVE);
            }
            actions.add(QuestionAction.DELETE);
        }
        if (topic.managedBy(by)) {
            if (status != QuestionStatus.ARCHIVED && status != QuestionStatus.APPROVED) {
                actions.add(QuestionAction.APPROVE);
            }
            if (status != QuestionStatus.REJECTED) {
                actions.add(QuestionAction.REJECT);
            }
            if (status == QuestionStatus.APPROVED && by.staff()) {
                actions.add(QuestionAction.SUSPEND);
            }
            if (status == QuestionStatus.SUSPENDED) {
                actions.add(QuestionAction.REINSTATE);
            }
            if (status == QuestionStatus.ARCHIVED) {
                actions.add(QuestionAction.RESTORE);
            }
        }
        return actions;
    }

    /** La difficulté de départ, écrite par Joutio ; les réponses des joueurs la corrigent ensuite. */
    public Question estimate(@Nullable Difficulty difficulty) {
        this.difficulty = difficulty;
        return this;
    }

    /** Ajoute les langues qui manquent, sans toucher à celles que l'équipe a pu corriger. */
    public Question translate(Map<Language, Wording> translations) {
        translations.forEach(wordings::putIfAbsent);
        index();
        return this;
    }

    public boolean covers(Collection<Language> languages) {
        return wordings.keySet().containsAll(languages);
    }

    /** Des humains ont vu la question ; ne pas répondre compte comme une erreur. */
    public Question answered(int answers, int correctAnswers) {
        this.answers += answers;
        this.correctAnswers += correctAnswers;
        if (this.answers >= ENOUGH_ANSWERS) {
            Difficulty observed = Difficulty.of(100.0 * this.correctAnswers / this.answers);
            if (observed != difficulty) {
                difficulty = observed;
                registerEvent(new QuestionDifficultyUpdated(id, topic.getId()));
            }
        }
        return this;
    }

    public static Problem notFound() {
        return new Problem(HttpStatus.NOT_FOUND, "urn:joutio:question:notFound", "This question does not exist");
    }

    private boolean editableBy(Requester by, Topic topic) {
        return topic.managedBy(by) || topic.readableBy(by) && creator.pointsTo(by.player())
                && (status == QuestionStatus.PENDING || status == QuestionStatus.REJECTED);
    }

    private void requireEditor(Requester by, Topic topic) {
        if (!editableBy(by, topic)) {
            throw notOwner();
        }
    }

    private void requireManager(Requester by, Topic topic) {
        if (!topic.managedBy(by)) {
            throw notOwner();
        }
    }

    /** Ce qui n'a de sens que dans le statut qu'on quitte. */
    private void leaveStatus() {
        switch (status) {
            case REJECTED -> rejectionReason = null;
            case SUSPENDED -> {
                suspensionReason = null;
                suspensionNote = null;
                suspendedAt = null;
                suspendedBy = null;
            }
            case ARCHIVED -> {
                archiveNote = null;
                archivedAt = null;
                archivedBy = null;
            }
            case PENDING, APPROVED -> { }
        }
    }

    private Question changed(Requester by, Instant now, QuestionEvent event) {
        updatedBy = Association.forId(by.player());
        updatedAt = now;
        registerEvent(event);
        return this;
    }

    private void index() {
        searchText = wordings.values().stream().map(it -> SearchText.of(it.text())).collect(Collectors.joining(" "));
        textFr = wordings.containsKey(Language.FR) ? SearchText.of(wordings.get(Language.FR).text()) : null;
        translated = wordings.containsKey(Language.EN);
    }

    private static Problem notOwner() {
        return new Problem(HttpStatus.FORBIDDEN, "urn:joutio:topic:notOwner", "The player's role in the topic team does not allow this action");
    }
}
