package com.joutio.matchmaking.service;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.valueobject.DrawRules;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.TopicMastery;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.progression.service.TopicMasteryService;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.TopicRules;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;

/** Réunit ce qu'il faut pour jouer : les Elo du moment, et sept questions écrites dans la langue des deux joueurs. */
@Service
@RequiredArgsConstructor
class GamePreparationService {

    private final PlayerService players;
    private final PlayerRatingService ratings;
    private final TopicMasteryService masteries;
    private final QuestionService questions;
    private final TopicService topics;
    private final GameService games;

    /** Rien si le sujet n'a pas sept questions dans toutes leurs langues. */
    Optional<GameIdentifier> start(Room room) {
        TopicIdentifier topic = room.getTopic().getId();
        List<PlayerIdentifier> humans = room.players();
        List<Question> drawn = questions.draw(topic, languages(humans), target(humans, topic), games.shown(topic, humans));
        if (!TopicRules.STANDARD.playable(drawn.size())) {
            return Optional.empty();
        }
        PlayerIdentifier first = room.getInitiator().getId();
        PlayerIdentifier second = room.getSecond().getId();
        PlayedTopic played = PlayedTopic.of(topics.find(topic).orElseThrow());
        return Optional.of(games.create(played, new Opponents(first, second, ratings.of(first).getRating(), ratings.of(second).getRating(), room.getBot()), drawn));
    }

    boolean playable(TopicIdentifier topic, Collection<PlayerIdentifier> humans) {
        return TopicRules.STANDARD.playable(questions.playable(topic, languages(humans)));
    }

    /** Le sujet que ces joueurs joueront : celui qui est choisi, sinon un tiré au hasard ; rien s'ils ne peuvent pas y jouer ensemble. */
    Optional<PlayedTopic> topic(@Nullable Association<Topic, TopicIdentifier> chosen, Collection<PlayerIdentifier> humans) {
        Optional<TopicIdentifier> topic = chosen == null
                ? drawTopic(humans)
                : Optional.of(chosen.getId()).filter(it -> playable(it, humans));
        return topic.flatMap(topics::find).filter(Topic::published).map(PlayedTopic::of);
    }

    /** Un sujet au hasard parmi ceux que ces joueurs peuvent jouer ensemble. */
    private Optional<TopicIdentifier> drawTopic(Collection<PlayerIdentifier> humans) {
        List<TopicIdentifier> published = new ArrayList<>(topics.published());
        Collections.shuffle(published);
        return published.stream().filter(it -> playable(it, humans)).findFirst();
    }

    private Set<Language> languages(Collection<PlayerIdentifier> humans) {
        return humans.stream().map(it -> players.find(it).orElseThrow().getLanguage()).collect(Collectors.toSet());
    }

    /** D'après l'XP moyenne sur le sujet de ceux qui y ont déjà joué. */
    private Difficulty target(Collection<PlayerIdentifier> humans, TopicIdentifier topic) {
        OptionalDouble average = humans.stream().flatMap(it -> masteries.of(it, topic).stream()).mapToInt(TopicMastery::getXp).average();
        return average.isEmpty() ? DrawRules.STANDARD.unknown() : DrawRules.STANDARD.difficulty(Math.round(average.getAsDouble()));
    }
}
