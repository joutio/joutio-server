package com.joutio.game.valueobject;

import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/** Plus le bot est difficile, plus il répond juste et vite. */
@RequiredArgsConstructor
public enum BotDifficulty {

    EASY(0.40, 3000, 6400),
    NORMAL(0.60, 2000, 5200),
    HARD(0.85, 1300, 3800);

    private final double correctProbability;
    private final long fastestMs;
    private final long slowestMs;

    public BotAnswer draw(Choice correct, RandomGenerator random) {
        Choice choice = correct;
        if (random.nextDouble() >= correctProbability) {
            List<Choice> wrong = Stream.of(Choice.values()).filter(it -> it != correct).toList();
            choice = wrong.get(random.nextInt(wrong.size()));
        }
        return new BotAnswer(choice, random.nextLong(fastestMs, slowestMs + 1));
    }
}
