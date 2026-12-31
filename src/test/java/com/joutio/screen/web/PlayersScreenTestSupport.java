package com.joutio.screen.web;

import com.joutio.identity.identifier.AccountIdentifier;
import static org.awaitility.Awaitility.await;

import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import java.util.Map;
import java.util.Set;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;

/** Les écrans qui parlent des joueurs : de quoi jouer des parties et écrire des progressions. */
abstract class PlayersScreenTestSupport extends ScreenTestSupport {

    @Autowired GameService games;
    @Autowired FollowService follows;

    String unique(String name) {
        return name + "_" + UUID.randomUUID().toString().substring(0, 6);
    }

    LocalDate today() {
        return LocalDate.now(ZoneId.of("Europe/Paris"));
    }

    /** Toutes les réactions inscrites sont faites. */
    void settled() {
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Long.class).single() == 0);
    }

    /** La copie du sujet qu'une partie garde, sous son nom d'alors. */
    PlayedTopic played(TopicIdentifier topic) {
        String name = jdbc.sql("select name from topic_names where topic_id = ? and language = 'FR'").param(topic.id()).query(String.class).single();
        return new PlayedTopic(topic, Map.of(Language.FR, new TopicName(name)), TopicCategory.HISTORY, null, null, false, Set.of());
    }

    /** Une partie que le second abandonne : le premier la gagne. */
    GameIdentifier wonBy(PlayerIdentifier winner, PlayerIdentifier loser, TopicIdentifier topic) {
        GameIdentifier game = games.create(played(topic), GameFixtures.opponents(winner, loser), GameFixtures.questions());
        games.forfeit(game, loser);
        // La progression se compte après la validation : une partie à la fois, comme dans la vie.
        settled();
        return game;
    }

    GameIdentifier trained(PlayerIdentifier player, TopicIdentifier topic) {
        PlayerIdentifier bot = new PlayerIdentifier(AccountIdentifier.SYSTEM.id());
        GameIdentifier game = games.create(played(topic), new Opponents(player, bot, 200, 200, BotDifficulty.EASY), GameFixtures.questions());
        games.forfeit(game, player);
        return game;
    }

    void duels(PlayerIdentifier player, int rating, int peak, int rated, int wins, int draws, int losses, int streak, int best) {
        jdbc.sql("insert into player_rating (id, player, rating, peak_rating, rated_games, version) values (?, ?, ?, ?, ?, 0)")
                .params(UUID.randomUUID(), player.id(), rating, peak, rated).update();
        jdbc.sql("insert into player_statistics (id, player, wins, draws, losses, win_streak, best_win_streak, best_score, perfect_duels, fast_answers, illustrated_answers, day_streak, best_day_streak, last_active_day, version) values (?, ?, ?, ?, ?, 0, 0, 0, 0, 0, 0, ?, ?, ?, 0)")
                .params(UUID.randomUUID(), player.id(), wins, draws, losses, streak, best, today()).update();
    }

    /** Un sujet joué {@code games} fois, et ses paliers débloqués à ces dates. */
    UUID topicGames(PlayerIdentifier player, TopicIdentifier topic, int games, int xp) {
        topicXp(player, topic, xp);
        jdbc.sql("update topic_mastery set games = ? where player = ? and topic = ?").params(games, player.id(), topic.id()).update();
        return jdbc.sql("select id from topic_mastery where player = ? and topic = ?").params(player.id(), topic.id()).query(UUID.class).single();
    }

    void title(UUID progress, String tier, Instant at) {
        jdbc.sql("insert into topic_mastery_titles (topic_mastery_id, tier, unlocked_at) values (?, ?, ?)")
                .params(progress, tier, at.atOffset(ZoneOffset.UTC)).update();
    }

    void reward(PlayerIdentifier player, LocalDate day) {
        jdbc.sql("insert into duel_gains (id, player, game, opponent, day, xp, victory_bonus, rating, rating_change, rated) values (?, ?, ?, ?, ?, 0, 0, 200, 0, false)")
                .params(UUID.randomUUID(), player.id(), UUID.randomUUID(), UUID.randomUUID(), day).update();
    }
}
