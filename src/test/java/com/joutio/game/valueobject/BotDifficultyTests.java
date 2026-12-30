package com.joutio.game.valueobject;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.topic.valueobject.Choice;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class BotDifficultyTests {

    static List<BotAnswer> draws(BotDifficulty difficulty, long seed) {
        Random random = new Random(seed);
        return IntStream.range(0, 4000).mapToObj(it -> difficulty.draw(Choice.C, random)).toList();
    }

    @ParameterizedTest
    @CsvSource({"EASY, 3000, 6400, 0.40", "NORMAL, 2000, 5200, 0.60", "HARD, 1300, 3800, 0.85"})
    void theBotStaysInItsWindowAndIsRightAsOftenAsItsDifficultySays(BotDifficulty difficulty, long fastest, long slowest, double rate) {
        List<BotAnswer> answers = draws(difficulty, 3);
        assertThat(answers).allSatisfy(it -> assertThat(it.thinkingMs()).isBetween(fastest, slowest));
        double right = answers.stream().filter(it -> it.botChoice() == Choice.C).count() / (double) answers.size();
        assertThat(right).isBetween(rate - 0.03, rate + 0.03);
    }

    @ParameterizedTest
    @EnumSource
    void theSameSeedDrawsTheSameAnswers(BotDifficulty difficulty) {
        assertThat(draws(difficulty, 42)).isEqualTo(draws(difficulty, 42));
    }
}
