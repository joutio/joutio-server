package com.joutio.topic.aggregate;

import static com.joutio.topic.TopicFixtures.topic;
import static com.joutio.topic.aggregate.TopicTests.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.entity.TopicMember;
import com.joutio.topic.event.TopicEvent.TopicMemberAdded;
import com.joutio.topic.event.TopicEvent.TopicMemberRemoved;
import com.joutio.topic.event.TopicEvent.TopicMemberRoleUpdated;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.shared.valueobject.Language;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TopicTeamTests {

    final Topic topic = topic();
    final PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());

    TeamRole role(PlayerIdentifier player) {
        return topic.member(player).map(TopicMember::getRole).orElse(null);
    }

    void add(PlayerIdentifier player, TeamRole role, boolean memberPremium) {
        topic.addMember(premiumOwner(topic), player, role, memberPremium, NOW);
    }

    @Test
    void onlyAPremiumManagerAddsAMember() {
        refused("authorization:premiumRequired", () -> topic.addMember(owner(topic), bob, TeamRole.WRITER, false, NOW));
        refused("topic:notOwner", () -> topic.addMember(stranger(), bob, TeamRole.WRITER, false, NOW));
        add(bob, TeamRole.WRITER, false);
        assertThat(role(bob)).isEqualTo(TeamRole.WRITER);
        assertThat(events(topic)).singleElement().isEqualTo(new TopicMemberAdded(topic.getId(), topic.team(), bob, TeamRole.WRITER, topic.getCreator().getId(), NOW));
    }

    @Test
    void addingAMemberAlreadyThereHasNoEffect() {
        add(bob, TeamRole.WRITER, false);
        add(bob, TeamRole.ADMIN, true);
        add(topic.getCreator().getId(), TeamRole.WRITER, false);
        assertThat(role(bob)).isEqualTo(TeamRole.WRITER);
        assertThat(role(topic.getCreator().getId())).isEqualTo(TeamRole.CREATOR);
        assertThat(events(topic)).hasSize(1);
    }

    @Test
    void theCreatorRoleIsNeverGiven() {
        refused("topic:notOwner", () -> add(bob, TeamRole.CREATOR, true));
        add(bob, TeamRole.WRITER, true);
        refused("topic:notOwner", () -> topic.changeRole(premiumOwner(topic), bob, TeamRole.CREATOR, true, NOW));
    }

    @Test
    void anAdministratorNeedsPremium() {
        refused("authorization:premiumRequired", () -> add(bob, TeamRole.ADMIN, false));
        add(bob, TeamRole.WRITER, false);
        refused("authorization:premiumRequired", () -> topic.changeRole(owner(topic), bob, TeamRole.ADMIN, false, NOW));
        topic.changeRole(owner(topic), bob, TeamRole.ADMIN, true, NOW);
        assertThat(role(bob)).isEqualTo(TeamRole.ADMIN);
        assertThat(events(topic)).last().isInstanceOf(TopicMemberRoleUpdated.class);
    }

    @Test
    void theCreatorKeepsTheirRole() {
        topic.changeRole(staff(), topic.getCreator().getId(), TeamRole.WRITER, false, NOW);
        assertThat(role(topic.getCreator().getId())).isEqualTo(TeamRole.CREATOR);
        refused("topic:notOwner", () -> topic.removeMember(staff(), topic.getCreator().getId(), NOW));
        assertThat(events(topic)).isEmpty();
    }

    @Test
    void changingTheRoleOfAStrangerIsRefused() {
        refused("topic:memberNotFound", () -> topic.changeRole(owner(topic), bob, TeamRole.WRITER, false, NOW));
    }

    @Test
    void aManagerRemovesAMember() {
        add(bob, TeamRole.WRITER, false);
        refused("topic:notOwner", () -> topic.removeMember(new Requester(bob, false, true), bob, NOW));
        topic.removeMember(owner(topic), bob, NOW);
        topic.removeMember(owner(topic), bob, NOW);
        assertThat(topic.team()).containsExactly(topic.getCreator().getId());
        assertThat(events(topic)).hasSize(2).last().isEqualTo(new TopicMemberRemoved(topic.getId(), topic.team(), bob));
    }

    @Test
    void anAdministratorWithoutPremiumActsAsAWriter() {
        add(bob, TeamRole.ADMIN, true);
        topic.rename(new Requester(bob, false, true), FREE, Language.FR, new TopicName("Géo"), NOW);
        refused("topic:notOwner", () -> topic.rename(new Requester(bob, false, false), FREE, Language.FR, new TopicName("Art"), NOW));
    }

    @Test
    void everyMemberButTheCreatorMayQuit() {
        add(bob, TeamRole.WRITER, false);
        refused("topic:notOwner", () -> topic.quit(owner(topic), NOW));
        topic.quit(new Requester(bob, false, false), NOW);
        topic.quit(new Requester(bob, false, false), NOW);
        assertThat(topic.team()).containsExactly(topic.getCreator().getId());
        assertThat(events(topic)).hasSize(2).last().isEqualTo(new TopicMemberRemoved(topic.getId(), topic.team(), bob));
    }

    @Test
    void aMemberWhoLeavesIsAnnounced() {
        add(bob, TeamRole.WRITER, false);
        topic.leave(bob, NOW);
        topic.leave(topic.getCreator().getId(), NOW);
        assertThat(topic.team()).containsExactly(topic.getCreator().getId());
        assertThat(events(topic)).last().isInstanceOf(TopicMemberRemoved.class);
    }
}
