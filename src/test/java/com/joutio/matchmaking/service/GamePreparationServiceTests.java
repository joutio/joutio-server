package com.joutio.matchmaking.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.joutio.game.GameFixtures;
import com.joutio.game.service.GameService;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.TopicMastery;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.progression.service.TopicMasteryService;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.Difficulty;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GamePreparationServiceTests {

    final PlayerService players = mock(PlayerService.class);
    final TopicMasteryService masteries = mock(TopicMasteryService.class);
    final QuestionService questions = mock(QuestionService.class);
    final GamePreparationService preparation = new GamePreparationService(players, mock(PlayerRatingService.class), masteries, questions, mock(TopicService.class), mock(GameService.class));

    /** Une XP vide : ce joueur n'a jamais joué le sujet. */
    @ParameterizedTest
    @CsvSource({",,MEDIUM", "0,0,EASY", "299,,EASY", "300,,MEDIUM", "999,,MEDIUM", "1000,,HARD", "2499,,HARD", "2500,,EXPERT", "5000,0,EXPERT", "599,0,MEDIUM"})
    void theDrawTargetsTheAverageTopicXpInBothLanguages(Integer first, Integer second, Difficulty target) {
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        PlayerIdentifier ada = player(topic, Language.FR, first);
        PlayerIdentifier bob = player(topic, Language.EN, second);
        preparation.start(new Room(GameFixtures.played(topic), RoomOrigin.CHALLENGE, ada, bob, null, Instant.EPOCH));
        verify(questions).draw(eq(topic), eq(Set.of(Language.FR, Language.EN)), eq(target), any());
    }

    PlayerIdentifier player(TopicIdentifier topic, Language language, Integer xp) {
        PlayerIdentifier id = new PlayerIdentifier(UUID.randomUUID());
        Player player = mock(Player.class);
        when(player.getLanguage()).thenReturn(language);
        when(players.find(id)).thenReturn(Optional.of(player));
        TopicMastery mastery = mock(TopicMastery.class);
        if (xp != null) {
            when(mastery.getXp()).thenReturn(xp);
            when(masteries.of(id, topic)).thenReturn(Optional.of(mastery));
        }
        return id;
    }
}
