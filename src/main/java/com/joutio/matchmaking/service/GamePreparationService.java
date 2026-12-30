package com.joutio.matchmaking.service;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.progression.service.TopicProgressService;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.Difficulty;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;

/** Réunit ce qu'il faut pour jouer : les Elo du moment, et sept questions écrites dans la langue des deux joueurs. */
@Service
@RequiredArgsConstructor
class GamePreparationService {

    private final PlayerService players;
    private final PlayerProgressService progress;
    private final TopicProgressService topicProgress;
    private final QuestionService questions;
    private final TopicService topics;
    private final GameService games;

    /** Rien si le sujet n'a pas sept questions dans toutes leurs langues. */
    Optional<GameIdentifier> start(Room room) {
        TopicIdentifier topic = room.getTopic().getId();
        List<PlayerIdentifier> humans = room.players();
        List<Question> drawn = questions.draw(topic, languages(humans), target(humans, topic), games.shown(topic, humans));
        if (drawn.size() < Topic.PLAYABLE) {
            return Optional.empty();
        }
        PlayerIdentifier first = room.getInitiator().getId();
        PlayerIdentifier second = room.getSecond().getId();
        PlayedTopic played = PlayedTopic.of(topics.find(topic).orElseThrow());
        return Optional.of(games.create(played, new Opponents(first, second, progress.of(first).getRating(), progress.of(second).getRating(), room.getBot()), drawn));
    }

    boolean playable(TopicIdentifier topic, Collection<PlayerIdentifier> humans) {
        return questions.playable(topic, languages(humans)) >= Topic.PLAYABLE;
    }

    private Set<Language> languages(Collection<PlayerIdentifier> humans) {
        return humans.stream().map(it -> players.find(it).orElseThrow().getLanguage()).collect(Collectors.toSet());
    }

    /** D'après l'XP moyenne sur le sujet de ceux qui y ont déjà joué. */
    private Difficulty target(Collection<PlayerIdentifier> humans, TopicIdentifier topic) {
        OptionalDouble average = humans.stream().flatMap(it -> topicProgress.of(it, topic).stream()).mapToInt(it -> it.getXp()).average();
        if (average.isEmpty()) {
            return Difficulty.MEDIUM;
        }
        long xp = Math.round(average.getAsDouble());
        if (xp >= 2_500) {
            return Difficulty.EXPERT;
        }
        if (xp >= 1_000) {
            return Difficulty.HARD;
        }
        if (xp >= 300) {
            return Difficulty.MEDIUM;
        }
        return Difficulty.EASY;
    }
}
