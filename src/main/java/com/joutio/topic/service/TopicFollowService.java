package com.joutio.topic.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.TopicFollow;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.TopicFollows;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class TopicFollowService {

    private final TopicFollows follows;
    private final Clock clock;

    public void follow(PlayerIdentifier player, TopicIdentifier topic) {
        if (find(player, topic).isEmpty()) {
            follows.save(new TopicFollow(player, topic, clock.instant()));
        }
    }

    public void unfollow(PlayerIdentifier player, TopicIdentifier topic) {
        find(player, topic).ifPresent(follow -> follows.delete(follow.end()));
    }

    @Transactional(readOnly = true)
    public boolean follows(PlayerIdentifier player, TopicIdentifier topic) {
        return find(player, topic).isPresent();
    }

    /** Les abonnés du sujet. */
    @Transactional(readOnly = true)
    public long followers(TopicIdentifier topic) {
        return follows.countByTopic(Association.forId(topic));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        follows.deleteAllOf(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    /** Les suivis partent avec le sujet. */
    @DomainEventHandler
    void on(TopicDeleted event) {
        follows.deleteAllOn(Association.forId(event.topic()));
    }

    private Optional<TopicFollow> find(PlayerIdentifier player, TopicIdentifier topic) {
        return follows.findByPlayerAndTopic(Association.forId(player), Association.forId(topic));
    }
}
