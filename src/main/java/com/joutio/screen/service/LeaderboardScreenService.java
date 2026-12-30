package com.joutio.screen.service;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.service.LeaderboardService;
import com.joutio.progression.service.TopicProgressService;
import com.joutio.progression.valueobject.LeaderboardRow;
import com.joutio.progression.valueobject.LeaderboardScope;
import com.joutio.screen.view.LeaderboardRowItem;
import com.joutio.screen.view.LeaderboardScreen;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

/** Tous les classements d'un sujet. Un joueur sans profil en est omis, sans décaler les rangs. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class LeaderboardScreenService {

    private final TopicService topics;
    private final PlayerService players;
    private final LeaderboardService leaderboards;
    private final TopicProgressService progress;
    private final PlayerCardService cards;
    private final Clock clock;

    /** Sans mois, un classement mensuel montre le mois en cours (UTC). */
    public LeaderboardScreen of(PlayerIdentifier me, TopicIdentifier id, LeaderboardScreen.Period period, @Nullable YearMonth asked,
                                LeaderboardScope scope, int page, int size) {
        Topic topic = topics.find(id)
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:topic:notFound", "This topic does not exist"));
        Optional<Player> reader = players.find(me);
        YearMonth month = null;
        if (period == LeaderboardScreen.Period.MONTHLY) {
            month = asked != null ? asked : YearMonth.now(clock.withZone(ZoneOffset.UTC));
        }
        return new LeaderboardScreen(
                TopicItem.of(topic, reader.map(Player::getLanguage).orElse(Language.FR)),
                period,
                month,
                scope,
                reader.map(Player::getCountry).map(country -> country.country()).orElse(null),
                rows(id, month, scope, me, PageRequest.of(page, size)),
                mine(id, month, scope, me));
    }

    /** La page des lignes : le rang est la position dans le classement, le total celui du classement. */
    SearchResponse<LeaderboardRowItem> rows(TopicIdentifier topic, @Nullable YearMonth month, LeaderboardScope scope, PlayerIdentifier me,
                                  Pageable pageable) {
        Page<LeaderboardRow> ranked = leaderboards.page(topic, month, scope, me, pageable);
        Map<PlayerIdentifier, PlayerCard> byId = cards.of(ranked.stream().map(row -> row.player().getId()).toList());
        List<LeaderboardRowItem> rows = new ArrayList<>();
        int rank = (int) pageable.getOffset();
        for (LeaderboardRow row : ranked) {
            rank++;
            PlayerCard card = byId.get(row.player().getId());
            if (card != null) {
                rows.add(new LeaderboardRowItem(rank, card, row.xp()));
            }
        }
        // Une `PageImpl` recompterait le total sur les seules lignes montrées.
        SearchResponse<LeaderboardRow> page = SearchResponse.of(ranked, Function.identity());
        return new SearchResponse<>(rows, page.pageNumber(), page.pageSize(), page.totalElements(), page.totalPages(), page.sorts(),
                page.first(), page.last(), page.empty());
    }

    @Nullable LeaderboardRowItem mine(TopicIdentifier topic, @Nullable YearMonth month, LeaderboardScope scope, PlayerIdentifier me) {
        OptionalInt rank = leaderboards.rank(topic, month, scope, me);
        PlayerCard card = cards.of(List.of(me)).get(me);
        if (rank.isEmpty() || card == null) {
            return null;
        }
        TopicProgress mine = progress.of(me, topic).orElseThrow();
        int xp = month == null ? mine.getXp() : mine.xpIn(month.atDay(1));
        return new LeaderboardRowItem(rank.getAsInt(), card, xp);
    }
}
