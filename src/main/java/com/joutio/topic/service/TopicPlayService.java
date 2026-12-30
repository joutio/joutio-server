package com.joutio.topic.service;

import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.repository.Topics;
import java.util.List;
import org.springframework.data.domain.Limit;
import com.joutio.topic.aggregate.TopicPlay;
import com.joutio.topic.event.TopicPlayed;
import com.joutio.topic.repository.TopicPlays;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.moments.DayHasPassed;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class TopicPlayService {

    private static final Duration TRENDING_WINDOW = Duration.ofHours(24);

    private final TopicPlays plays;
    private final TopicService topics;
    private final Topics catalog;
    private final QuestionService questions;
    private final Clock clock;

    /** « En ce moment » : les sujets publiés les plus joués sur les dernières 24 h. */
    @Transactional(readOnly = true)
    public List<Topic> trending(int limit) {
        return catalog.trending(clock.instant().minus(TRENDING_WINDOW), Limit.of(limit));
    }

    @ApplicationModuleListener
    void on(TopicPlayed event) {
        if (!plays.existsById(event.play()) && topics.find(event.topic()).isPresent()) {
            plays.save(new TopicPlay(event.play(), event.topic(), event.endedAt()));
            topics.played(event.topic());
            event.answers().forEach(questions::answered);
        }
    }

    @DomainEventHandler
    void on(DayHasPassed day) {
        plays.deleteOlderThan(clock.instant().minus(Duration.ofDays(2)));
    }
}
