package com.joutio.topic.aggregate;

import static com.joutio.topic.TopicFixtures.topic;
import static com.joutio.topic.aggregate.TopicTests.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.QuestionAction;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.Wording;
import java.util.Map;
import org.springframework.test.util.ReflectionTestUtils;
import com.joutio.topic.valueobject.ClosureReason;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.SuspensionReason;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicAction;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicPlan;
import java.util.EnumSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.Test;

/** {@code ADD_QUESTION} et {@code MODERATE} désignent des actions sur les questions, vérifiées sur les questions elles-mêmes. */
class ActionTests {

    enum Who {CREATOR, FREE_CREATOR, PREMIUM_ADMIN, FREE_ADMIN, WRITER, STRANGER, STAFF}

    enum State {DRAFT, CLOSED, PUBLISHED, OFFICIAL, FROZEN}

    final PlayerIdentifier member = new PlayerIdentifier(UUID.randomUUID());
    final PlayerIdentifier writer = new PlayerIdentifier(UUID.randomUUID());

    Topic topic(State state) {
        Topic topic = com.joutio.topic.TopicFixtures.topic();
        topic.addMember(premiumOwner(topic), member, TeamRole.ADMIN, true, NOW);
        topic.addMember(premiumOwner(topic), writer, TeamRole.WRITER, false, NOW);
        if (state == State.PUBLISHED || state == State.OFFICIAL || state == State.FROZEN) {
            publish(topic, owner(topic), 0, 7);
        }
        if (state == State.OFFICIAL) {
            topic.markOfficial(staff(), true, NOW);
        }
        if (state == State.CLOSED) {
            topic.close(staff(), new ClosureReason("motif"), NOW);
        }
        return topic;
    }

    Requester requester(Who who, Topic topic) {
        return switch (who) {
            case CREATOR -> premiumOwner(topic);
            case FREE_CREATOR -> owner(topic);
            case PREMIUM_ADMIN -> new Requester(member, false, true);
            case FREE_ADMIN -> new Requester(member, false, false);
            case WRITER -> new Requester(writer, false, true);
            case STRANGER -> stranger();
            case STAFF -> staff();
        };
    }

    @Test
    void theActionsMatchTheRules() {
        for (Who who : Who.values()) {
            for (State state : State.values()) {
                for (TopicAction action : EnumSet.complementOf(EnumSet.of(TopicAction.ADD_QUESTION, TopicAction.MODERATE))) {
                    check(who, state, action);
                }
            }
        }
    }

    @Test
    void theQuestionActionsMatchTheRules() {
        for (Who who : Who.values()) {
            for (State state : State.values()) {
                for (QuestionStatus status : QuestionStatus.values()) {
                    for (boolean written : new boolean[] {false, true}) {
                        for (QuestionAction action : QuestionAction.values()) {
                            check(who, state, status, written, action);
                        }
                    }
                }
            }
        }
    }

    /** Sur la question d'un autre, puis sur la sienne. Un retour en attente dans un sujet gelé est offert, puis refusé par le plafond. */
    void check(Who who, State state, QuestionStatus status, boolean written, QuestionAction action) {
        Topic topic = topic(state);
        Requester by = requester(who, topic);
        CreatorStanding standing = new CreatorStanding(TopicPlan.FREE, state == State.FROZEN ? 2 : 0);
        PlayerIdentifier author = written ? by.player() : new PlayerIdentifier(UUID.randomUUID());
        Question question = new Question(new QuestionIdentifier(UUID.randomUUID()), topic.getId(), author,
                Map.of(Language.FR, new Wording("?", "a", "b", "c", "d", null)), Choice.A, null, NOW);
        ReflectionTestUtils.setField(question, "status", status);
        boolean offered = question.actionsOf(by, topic, topic.frozen(standing)).contains(action);
        boolean capped = state == State.FROZEN && who != Who.STAFF
                && (action == QuestionAction.RESUBMIT || action == QuestionAction.RESTORE);
        Runnable attempt = switch (action) {
            case EDIT -> () -> question.correct(by, topic, standing, Choice.B, NOW);
            case APPROVE -> () -> question.approve(by, topic, NOW);
            case REJECT -> () -> question.reject(by, topic, "motif", NOW);
            case RESUBMIT -> () -> question.resubmit(by, topic, standing, 0, NOW);
            case SUSPEND -> () -> question.suspend(by, SuspensionReason.MANUAL, null, NOW);
            case REINSTATE -> () -> question.reinstate(by, topic, NOW);
            case ARCHIVE -> () -> question.archive(by, topic, null, NOW);
            case RESTORE -> () -> question.restore(by, topic, standing, 0, NOW);
            case DELETE -> () -> question.delete(by, topic);
        };
        Throwable refusal = catchThrowable(attempt::run);
        String what = who + " " + state + " " + status + (written ? " own " : " other ") + action;
        if (offered && !capped) {
            assertThat(refusal).as(what).isNull();
            assertThat(QuestionTests.events(question)).as(what).hasSize(1);
        } else {
            if (refusal != null) {
                assertThat(refusal).as(what).isInstanceOf(Problem.class);
            }
            assertThat(QuestionTests.events(question)).as(what).isEmpty();
        }
    }

    void check(Who who, State state, TopicAction action) {
        Topic topic = topic(state);
        Requester by = requester(who, topic);
        CreatorStanding standing = new CreatorStanding(TopicPlan.FREE, state == State.FROZEN ? 2 : 0);
        boolean offered = topic.actionsOf(by, topic.frozen(standing)).contains(action);
        int before = events(topic).size();
        BiConsumer<Topic, Requester> attempt = switch (action) {
            case EDIT -> (it, me) -> it.rename(me, standing, Language.FR, new TopicName("Géo"), NOW);
            case PUBLISH -> (it, me) -> it.publish(me, standing, 7, 7, NOW);
            case UNPUBLISH -> (it, me) -> it.unpublish(me, NOW);
            case DELETE -> (it, me) -> it.delete(me);
            case MANAGE_TEAM -> (it, me) -> it.removeMember(me, writer, NOW);
            case ADD_MEMBERS -> (it, me) -> it.addMember(me, new PlayerIdentifier(UUID.randomUUID()), TeamRole.WRITER, false, NOW);
            case LEAVE -> (it, me) -> it.quit(me, NOW);
            case CLOSE -> (it, me) -> it.close(me, new ClosureReason("motif"), NOW);
            case REOPEN -> (it, me) -> it.reopen(me, NOW);
            case MARK_OFFICIAL -> (it, me) -> it.markOfficial(me, true, NOW);
            case UNMARK_OFFICIAL -> (it, me) -> it.markOfficial(me, false, NOW);
            default -> throw new IllegalStateException();
        };
        Throwable refusal = catchThrowable(() -> attempt.accept(topic, by));
        String what = who + " " + state + " " + action;
        if (offered) {
            assertThat(refusal).as(what).isNull();
            assertThat(events(topic)).as(what).hasSize(before + 1);
        } else {
            if (refusal != null) {
                assertThat(refusal).as(what).isInstanceOf(Problem.class);
            }
            assertThat(events(topic)).as(what).hasSize(before);
        }
    }
}
