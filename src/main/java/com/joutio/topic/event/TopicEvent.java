package com.joutio.topic.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.UnpublicationReason;
import java.time.Instant;
import java.util.List;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

/** Ce qui arrive à un sujet ; {@code team} est son équipe après le changement. */
public sealed interface TopicEvent extends DomainEvent {

    TopicIdentifier topic();

    List<PlayerIdentifier> team();

    record TopicCreated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicNameUpdated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicDescriptionUpdated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicCategoryUpdated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicBannerUpdated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicPictogramUpdated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicTitlesUpdated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicPublished(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicUnpublished(TopicIdentifier topic, List<PlayerIdentifier> team, UnpublicationReason reason, @Nullable PlayerIdentifier by, Instant unpublishedAt) implements TopicEvent {}

    record TopicDeleted(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicMemberAdded(TopicIdentifier topic, List<PlayerIdentifier> team, PlayerIdentifier member, TeamRole role,
                            PlayerIdentifier by, Instant addedAt) implements TopicEvent {}

    record TopicMemberRemoved(TopicIdentifier topic, List<PlayerIdentifier> team, PlayerIdentifier member) implements TopicEvent {}

    record TopicMemberRoleUpdated(TopicIdentifier topic, List<PlayerIdentifier> team, PlayerIdentifier member, TeamRole role) implements TopicEvent {}

    record TopicClosed(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicReopened(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}

    record TopicOfficialUpdated(TopicIdentifier topic, List<PlayerIdentifier> team) implements TopicEvent {}
}
