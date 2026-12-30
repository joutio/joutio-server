package com.joutio.progression.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.entity.TopicMonth;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TopicProgressTests {

    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    final TopicProgress progress = new TopicProgress(new PlayerIdentifier(UUID.randomUUID()), new TopicIdentifier(UUID.randomUUID()));

    @Test
    void theTitlesKeepTheirThresholds() {
        assertThat(TitleTier.values()).extracting(TitleTier::name).containsExactly("FER", "BRONZE", "ARGENT", "OR", "PLATINE", "EMERAUDE", "DIAMANT");
        assertThat(TitleTier.values()).extracting(TitleTier::getXp).containsExactly(0, 500, 1_500, 4_000, 9_000, 21_000, 45_000);
    }

    @Test
    void theFirstDuelOpensIronEvenWithoutAPoint() {
        assertThat(progress.gain(0, NOW)).containsExactly(TitleTier.FER);
        assertThat(progress.gain(499, NOW)).isEmpty();
        assertThat(progress.gain(1, NOW)).containsExactly(TitleTier.BRONZE);
    }

    @Test
    void aDuelCanOpenSeveralTitles() {
        assertThat(progress.gain(1_600, NOW)).containsExactly(TitleTier.FER, TitleTier.BRONZE, TitleTier.ARGENT);
        assertThat(progress.getTitles()).containsOnlyKeys(TitleTier.FER, TitleTier.BRONZE, TitleTier.ARGENT);
    }

    @Test
    void theXpIsAlsoCountedByUtcMonth() {
        progress.gain(10, Instant.parse("2026-11-30T23:59:59Z"));
        progress.gain(20, NOW);
        progress.gain(30, NOW);
        assertThat(progress.getMonths()).extracting(TopicMonth::getMonth, TopicMonth::getXp)
                .containsExactly(tuple(LocalDate.of(2026, 11, 1), 10), tuple(LocalDate.of(2026, 12, 1), 50));
        assertThat(progress.xpIn(LocalDate.of(2026, 12, 1))).isEqualTo(50);
        assertThat(progress.xpIn(LocalDate.of(2026, 10, 1))).isZero();
        // Chaque mois porte le sujet et le joueur : le classement du mois se lit sans la table des progressions.
        assertThat(progress.getMonths()).allSatisfy(month -> {
            assertThat(month.getPlayer()).isEqualTo(progress.getPlayer());
            assertThat(month.getTopic()).isEqualTo(progress.getTopic());
        });
        assertThat(progress.getXp()).isEqualTo(60);
        assertThat(progress.getGames()).isEqualTo(3);
    }
}
