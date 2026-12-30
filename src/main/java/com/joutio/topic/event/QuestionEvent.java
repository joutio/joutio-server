package com.joutio.topic.event;

import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à une question ; {@code approved} dit qu'elle comptait parmi les questions approuvées avant le changement. */
public sealed interface QuestionEvent extends DomainEvent {

    QuestionIdentifier question();

    TopicIdentifier topic();

    record QuestionCreated(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionContentUpdated(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionCorrectAnswerUpdated(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionImageUpdated(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionApproved(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionRejected(QuestionIdentifier question, TopicIdentifier topic, boolean approved) implements QuestionEvent {}

    record QuestionResubmitted(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionSuspended(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionReinstated(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionArchived(QuestionIdentifier question, TopicIdentifier topic, boolean approved) implements QuestionEvent {}

    record QuestionRestored(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}

    record QuestionDeleted(QuestionIdentifier question, TopicIdentifier topic, boolean approved) implements QuestionEvent {}

    record QuestionDifficultyUpdated(QuestionIdentifier question, TopicIdentifier topic) implements QuestionEvent {}
}
