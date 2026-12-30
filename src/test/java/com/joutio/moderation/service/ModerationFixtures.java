package com.joutio.moderation.service;

import static com.joutio.topic.TopicFixtures.question;
import static org.awaitility.Awaitility.await;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

/** Des joueurs inscrits, un sujet et ses sept questions, et les parties qu'ils y jouent. */
final class ModerationFixtures {

    private ModerationFixtures() {}

    static PlayerIdentifier player(AccountService accounts, PlayerService players) {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@joutio.test"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    static Topic topic(Topics topics, PlayerIdentifier creator) {
        return topics.save(new Topic(new TopicIdentifier(UUID.randomUUID()), creator, Map.of(Language.FR, new TopicName("Histoire")),
                TopicCategory.HISTORY, Instant.now()));
    }

    static List<Question> questions(Questions questions, Topic topic) {
        return IntStream.range(0, 7).mapToObj(it -> questions.save(question(topic, null, Language.FR, Language.EN))).toList();
    }

    static GameIdentifier game(GameService games, Topic topic, List<Question> questions, PlayerIdentifier first, PlayerIdentifier second) {
        PlayedTopic played = new PlayedTopic(topic.getId(), Map.of(Language.FR, new TopicName("Histoire")), TopicCategory.HISTORY, null,
                null, false, Set.of());
        return games.create(played, new Opponents(first, second, 1200, 1200, null), questions);
    }

    static GameIdentifier finished(GameService games, Topic topic, List<Question> questions, PlayerIdentifier first, PlayerIdentifier second) {
        GameIdentifier game = game(games, topic, questions, first, second);
        games.forfeit(game, second);
        return game;
    }
}
