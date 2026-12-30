package com.joutio.topic.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.valueobject.TeamRole;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** L'équipe d'un sujet : qui la compose, avec quel rôle. */
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class TopicTeamService {

    private final Topics topics;
    private final TopicService topicService;
    private final AccountService accounts;
    private final Clock clock;

    public void add(TopicIdentifier id, PlayerIdentifier me, PlayerIdentifier member, TeamRole role) {
        Topic topic = require(id);
        topics.save(topic.addMember(topicService.requester(me), member, role, premium(member), clock.instant()));
    }

    public void changeRole(TopicIdentifier id, PlayerIdentifier me, PlayerIdentifier member, TeamRole role) {
        Topic topic = require(id);
        topics.save(topic.changeRole(topicService.requester(me), member, role, premium(member), clock.instant()));
    }

    public void remove(TopicIdentifier id, PlayerIdentifier me, PlayerIdentifier member) {
        Topic topic = require(id);
        topics.save(topic.removeMember(topicService.requester(me), member, clock.instant()));
    }

    public void leave(TopicIdentifier id, PlayerIdentifier me) {
        topics.save(require(id).quit(topicService.requester(me), clock.instant()));
    }

    private Topic require(TopicIdentifier id) {
        return topics.findForChangeById(id).orElseThrow(TopicService::notFound);
    }

    private boolean premium(PlayerIdentifier player) {
        return accounts.premium(new AccountIdentifier(player.id()));
    }
}
