package com.joutio.game;

import com.joutio.topic.valueobject.Choice;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import java.util.Set;
import com.joutio.topic.aggregate.Question;
import java.time.Instant;
import com.joutio.topic.valueobject.Wording;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

public class GameFixtures {

    public static final PlayerIdentifier ADA = new PlayerIdentifier(UUID.randomUUID());
    public static final PlayerIdentifier BOB = new PlayerIdentifier(UUID.randomUUID());
    public static final TopicIdentifier HISTORY = new TopicIdentifier(UUID.randomUUID());

    public static final PlayedTopic PLAYED = played(HISTORY);

    public static PlayedTopic played(TopicIdentifier topic) {
        return new PlayedTopic(topic, Map.of(Language.FR, new TopicName("Histoire")), TopicCategory.HISTORY, null, null, false, Set.of());
    }

    /** Sept questions dont la bonne réponse est toujours A. */
    public static List<Question> questions() {
        return IntStream.rangeClosed(1, 7).mapToObj(it -> new Question(new QuestionIdentifier(UUID.randomUUID()), HISTORY, ADA,
                Map.of(Language.FR, new Wording("Question " + it, "a", "b", "c", "d", null)), Choice.A, null, Instant.EPOCH)).toList();
    }

    /** Sept questions en français et en anglais, les deux premières sur une image ; la bonne réponse est toujours A. */
    public static List<Question> illustratedQuestions() {
        return IntStream.rangeClosed(1, 7).mapToObj(it -> new Question(new QuestionIdentifier(UUID.randomUUID()), HISTORY, ADA,
                Map.of(Language.FR, new Wording("Question " + it, "a", "b", "c", "d", null), Language.EN, new Wording("English " + it, "a", "b", "c", "d", null)),
                Choice.A, it <= 2 ? "image-" + it + ".webp" : null, Instant.EPOCH)).toList();
    }

    public static Opponents opponents(PlayerIdentifier first, PlayerIdentifier second) {
        return new Opponents(first, second, 1200, 1300, null);
    }
}
