package com.joutio.progression.service;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.repository.TopicProgresses;
import com.joutio.progression.valueobject.LeaderboardRow;
import com.joutio.progression.valueobject.LeaderboardScope;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le classement d'un sujet, depuis toujours ou sur un mois (UTC) : la meilleure XP d'abord, les ex aequo par identifiant de
 * joueur, le rang étant la position. Un joueur sans XP sur la période n'y est pas.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class LeaderboardService {

    private final TopicProgresses topics;
    private final FollowService follows;
    private final PlayerService players;

    public Page<LeaderboardRow> page(TopicIdentifier topic, @Nullable YearMonth month, LeaderboardScope scope, PlayerIdentifier reader,
                                     Pageable pageable) {
        Association<Topic, TopicIdentifier> ranked = Association.forId(topic);
        Optional<List<Association<Player, PlayerIdentifier>>> among = among(scope, reader);
        if (month == null) {
            return among.map(it -> topics.findAllTimeAmong(ranked, it, pageable)).orElseGet(() -> topics.findAllTime(ranked, pageable));
        }
        LocalDate day = month.atDay(1);
        return among.map(it -> topics.findMonthAmong(ranked, day, it, pageable)).orElseGet(() -> topics.findMonth(ranked, day, pageable));
    }

    public OptionalInt rank(TopicIdentifier topic, @Nullable YearMonth month, LeaderboardScope scope, PlayerIdentifier reader) {
        Association<Topic, TopicIdentifier> ranked = Association.forId(topic);
        Association<Player, PlayerIdentifier> player = Association.forId(reader);
        int xp = topics.findByPlayerAndTopic(player, ranked)
                .map(progress -> month == null ? progress.getXp() : progress.xpIn(month.atDay(1)))
                .orElse(0);
        if (xp == 0) {
            return OptionalInt.empty();
        }
        Optional<List<Association<Player, PlayerIdentifier>>> among = among(scope, reader);
        long before;
        if (month == null) {
            before = among.map(it -> topics.countBeforeAmong(ranked, xp, player, it)).orElseGet(() -> topics.countBefore(ranked, xp, player));
        } else {
            LocalDate day = month.atDay(1);
            before = among.map(it -> topics.countMonthBeforeAmong(ranked, day, xp, player, it))
                    .orElseGet(() -> topics.countMonthBefore(ranked, day, xp, player));
        }
        return OptionalInt.of(Math.toIntExact(before) + 1);
    }

    /** Les joueurs classés pour ce lecteur, vide pour le monde : un lecteur sans pays y est aussi. */
    private Optional<List<Association<Player, PlayerIdentifier>>> among(LeaderboardScope scope, PlayerIdentifier reader) {
        Optional<Stream<PlayerIdentifier>> identifiers = switch (scope) {
            case WORLD -> Optional.empty();
            case FOLLOWING -> Optional.of(Stream.concat(Stream.of(reader), follows.followedBy(reader).stream()));
            case COUNTRY -> players.find(reader).map(Player::getCountry).map(country -> players.from(country).stream());
        };
        return identifiers.map(it -> it.map(Association::<Player, PlayerIdentifier>forId).toList());
    }
}
