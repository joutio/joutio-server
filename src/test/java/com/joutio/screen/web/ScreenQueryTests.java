package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Sans les minuteurs : les statistiques d'Hibernate comptent les requêtes de toute l'application. */
@SpringBootTest(properties = "spring.modulith.moments.enabled=false")
class ScreenQueryTests extends ScreenTestSupport {

    @Autowired EntityManagerFactory factory;
    @Autowired GameService games;
    @Autowired BlockService blocks;

    /** Les horloges des duels et des défis lisent la base chaque seconde : de trois lectures, la plus sobre n'est que celle de l'écran. */
    private long statements(PlayerIdentifier me, String uri) throws Exception {
        long statements = Long.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            statements = Math.min(statements, measured(me, uri));
        }
        return statements;
    }

    private long measured(PlayerIdentifier me, String uri) throws Exception {
        Statistics statistics = factory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        screen(me, uri);
        long statements = statistics.getPrepareStatementCount();
        statistics.setStatisticsEnabled(false);
        return statements;
    }

    @Test
    void aHistoryPageHasAFixedNumberOfQueries() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        for (int i = 0; i < 21; i++) {
            PlayerIdentifier opponent = player();
            GameIdentifier game = games.create(GameFixtures.played(rome), GameFixtures.opponents(ada, opponent), GameFixtures.questions());
            games.forfeit(game, opponent);
            await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Long.class).single() == 0);
        }

        assertThat(statements(ada, "history?size=20")).isPositive().isEqualTo(statements(ada, "history?size=2"));
    }

    @Test
    void theShellAndTheBlockedPlayersHaveAFixedNumberOfQueries() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        TopicIdentifier rome = topic("Rome");
        for (PlayerIdentifier me : new PlayerIdentifier[] {ada, bob}) {
            for (int i = 0; i < (me.equals(ada) ? 4 : 1); i++) {
                PlayerIdentifier other = player();
                games.create(GameFixtures.played(rome), GameFixtures.opponents(me, other), GameFixtures.questions());
                blocks.block(me, other);
            }
        }

        assertThat(statements(ada, "shell")).isPositive().isEqualTo(statements(bob, "shell"));
        assertThat(statements(ada, "settings/blocked")).isPositive().isEqualTo(statements(bob, "settings/blocked"));
    }

    @Test
    void aTopicsPageHasAFixedNumberOfQueries() throws Exception {
        PlayerIdentifier ada = player();
        for (int i = 0; i < 21; i++) {
            topicFollows.follow(ada, topic("Sujet " + i));
        }
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Long.class).single() == 0);

        for (String screen : new String[] {"topics?", "topics?scope=FOLLOWED&", "home/followed?"}) {
            assertThat(statements(ada, screen + "size=20")).as(screen).isPositive().isEqualTo(statements(ada, screen + "size=2"));
        }
    }

    @Test
    void theTopicsOfTheStaffHaveAFixedNumberOfQueries() throws Exception {
        PlayerIdentifier staff = player();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
        for (int i = 0; i < 21; i++) {
            topic("Sujet " + i, "HISTORY", "PUBLISHED", player().id(), 0, Instant.now());
        }
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Long.class).single() == 0);

        assertThat(statements(staff, "/api/admin/screens/topics?size=20")).isPositive()
                .isEqualTo(statements(staff, "/api/admin/screens/topics?size=2"));
    }
}
