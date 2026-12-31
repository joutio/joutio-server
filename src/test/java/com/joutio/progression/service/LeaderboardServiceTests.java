package com.joutio.progression.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.Country;
import com.joutio.progression.aggregate.TopicMastery;
import com.joutio.progression.repository.TopicMasteries;
import com.joutio.progression.valueobject.LeaderboardRow;
import com.joutio.progression.valueobject.LeaderboardScope;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.transaction.support.TransactionTemplate;

@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES, extraIncludes = "identity")
@Import(TestcontainersConfiguration.class)
class LeaderboardServiceTests {

    static final YearMonth NOVEMBER = YearMonth.of(2026, 11);
    static final YearMonth DECEMBER = YearMonth.of(2026, 12);
    static final Instant IN_DECEMBER = Instant.parse("2026-12-10T12:00:00Z");

    @Autowired LeaderboardService leaderboards;
    @Autowired TopicMasteries masteries;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired FollowService follows;
    @Autowired TransactionTemplate transactions;
    TopicIdentifier topic;

    @BeforeEach
    void topic() {
        topic = new TopicIdentifier(UUID.randomUUID());
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@joutio.test"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    PlayerIdentifier scored(int xp) {
        PlayerIdentifier player = player();
        score(player, xp, IN_DECEMBER);
        return player;
    }

    void score(PlayerIdentifier player, int xp, Instant at) {
        transactions.executeWithoutResult(status -> {
            TopicMastery progress = masteries.findByPlayerAndTopic(Association.forId(player), Association.forId(topic))
                    .orElseGet(() -> new TopicMastery(player, topic));
            progress.gain(xp, at);
            masteries.save(progress);
        });
    }

    List<PlayerIdentifier> ranked(@Nullable YearMonth month, LeaderboardScope scope, PlayerIdentifier reader) {
        return leaderboards.page(topic, month, scope, reader, PageRequest.of(0, 50)).map(it -> it.player().getId()).getContent();
    }

    /** L'ordre de la base : celui des identifiants écrits, non signé. */
    static List<PlayerIdentifier> byIdentifier(PlayerIdentifier... players) {
        return Arrays.stream(players).sorted(Comparator.comparing((PlayerIdentifier it) -> it.id().toString())).toList();
    }

    @Test
    void tiesAreOrderedByPlayer() {
        PlayerIdentifier first = scored(100);
        PlayerIdentifier second = scored(100);
        PlayerIdentifier third = scored(100);
        PlayerIdentifier best = scored(300);
        List<PlayerIdentifier> expected = new ArrayList<>(List.of(best));
        expected.addAll(byIdentifier(first, second, third));

        assertThat(ranked(null, LeaderboardScope.WORLD, first)).containsExactlyElementsOf(expected);
        assertThat(ranked(DECEMBER, LeaderboardScope.WORLD, first)).containsExactlyElementsOf(expected);
    }

    @Test
    void theRankIsThePositionInTheList() {
        PlayerIdentifier reader = scored(100);
        players.updateCountry(reader, new Country("FR"));
        for (int xp : new int[] {100, 100, 250, 40, 900}) {
            PlayerIdentifier other = scored(xp);
            players.updateCountry(other, new Country("FR"));
            follows.follow(reader, other);
        }
        for (YearMonth month : new YearMonth[] {null, DECEMBER}) {
            for (LeaderboardScope scope : LeaderboardScope.values()) {
                Page<LeaderboardRow> all = leaderboards.page(topic, month, scope, reader, PageRequest.of(0, 50));
                assertThat(all.getTotalElements()).as("%s %s", scope, month).isEqualTo(6);
                List<PlayerIdentifier> list = all.map(it -> it.player().getId()).getContent();
                List<PlayerIdentifier> paged = IntStream.range(0, 3)
                        .mapToObj(page -> leaderboards.page(topic, month, scope, reader, PageRequest.of(page, 2)))
                        .flatMap(page -> page.stream().map(it -> it.player().getId())).toList();
                assertThat(paged).containsExactlyElementsOf(list);
                for (int i = 0; i < list.size(); i++) {
                    if (scope != LeaderboardScope.FOLLOWING || list.get(i).equals(reader)) {
                        assertThat(leaderboards.rank(topic, month, scope, list.get(i))).as("%s %s %d", scope, month, i).isEqualTo(OptionalInt.of(i + 1));
                    }
                }
            }
        }
    }

    @Test
    void aMonthOnlyCountsItsOwnXp() {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        score(ada, 100, Instant.parse("2026-11-30T23:59:59Z"));
        score(ada, 10, Instant.parse("2026-12-01T00:00:00Z"));
        score(bob, 50, IN_DECEMBER);

        assertThat(ranked(DECEMBER, LeaderboardScope.WORLD, ada)).containsExactly(bob, ada);
        assertThat(ranked(NOVEMBER, LeaderboardScope.WORLD, ada)).containsExactly(ada);
        assertThat(ranked(null, LeaderboardScope.WORLD, ada)).containsExactly(ada, bob);
        assertThat(leaderboards.page(topic, DECEMBER, LeaderboardScope.WORLD, ada, PageRequest.of(0, 50))).extracting(LeaderboardRow::xp).containsExactly(50, 10);
        assertThat(leaderboards.rank(topic, NOVEMBER, LeaderboardScope.WORLD, bob)).isEmpty();
        assertThat(leaderboards.rank(topic, DECEMBER, LeaderboardScope.WORLD, ada)).isEqualTo(OptionalInt.of(2));
    }

    @Test
    void aPlayerWithoutXpHasNoRank() {
        PlayerIdentifier ada = scored(0);
        PlayerIdentifier bob = scored(10);
        PlayerIdentifier eve = player();

        assertThat(ranked(null, LeaderboardScope.WORLD, ada)).containsExactly(bob);
        assertThat(ranked(DECEMBER, LeaderboardScope.WORLD, ada)).containsExactly(bob);
        assertThat(leaderboards.rank(topic, null, LeaderboardScope.WORLD, ada)).isEmpty();
        assertThat(leaderboards.rank(topic, DECEMBER, LeaderboardScope.WORLD, ada)).isEmpty();
        assertThat(leaderboards.rank(topic, null, LeaderboardScope.WORLD, eve)).isEmpty();
    }

    @Test
    void followingIncludesTheReader() {
        PlayerIdentifier ada = scored(10);
        PlayerIdentifier bob = scored(30);
        scored(20);
        follows.follow(ada, bob);

        assertThat(ranked(null, LeaderboardScope.FOLLOWING, ada)).containsExactly(bob, ada);
        assertThat(ranked(DECEMBER, LeaderboardScope.FOLLOWING, ada)).containsExactly(bob, ada);
        assertThat(leaderboards.rank(topic, null, LeaderboardScope.FOLLOWING, ada)).isEqualTo(OptionalInt.of(2));
        assertThat(ranked(null, LeaderboardScope.FOLLOWING, bob)).containsExactly(bob);

        follows.unfollow(ada, bob);
        assertThat(ranked(null, LeaderboardScope.FOLLOWING, ada)).containsExactly(ada);
    }

    @Test
    void aCountryRanksItsPlayers() {
        PlayerIdentifier ada = scored(10);
        PlayerIdentifier bob = scored(30);
        PlayerIdentifier eve = scored(20);
        players.updateCountry(ada, new Country("FR"));
        players.updateCountry(bob, new Country("BE"));
        players.updateCountry(eve, new Country("FR"));

        assertThat(ranked(null, LeaderboardScope.COUNTRY, ada)).containsExactly(eve, ada);
        assertThat(leaderboards.rank(topic, DECEMBER, LeaderboardScope.COUNTRY, ada)).isEqualTo(OptionalInt.of(2));

        // Le pays est lu au moment du classement.
        players.updateCountry(bob, new Country("FR"));
        assertThat(ranked(null, LeaderboardScope.COUNTRY, ada)).containsExactly(bob, eve, ada);
    }

    @Test
    void noCountryRanksTheWorld() {
        PlayerIdentifier ada = scored(10);
        PlayerIdentifier bob = scored(30);
        players.updateCountry(bob, new Country("BE"));

        assertThat(ranked(null, LeaderboardScope.COUNTRY, ada)).containsExactly(bob, ada);
        assertThat(leaderboards.rank(topic, null, LeaderboardScope.COUNTRY, ada)).isEqualTo(OptionalInt.of(2));
    }
}
