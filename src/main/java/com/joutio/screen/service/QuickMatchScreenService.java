package com.joutio.screen.service;

import com.joutio.matchmaking.aggregate.QuickMatch;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.problem.QuickMatchProblem.QuickMatchNotFound;
import com.joutio.matchmaking.service.QuickMatchService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.QuickMatchScreen;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Une partie rapide, lisible par son seul joueur. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class QuickMatchScreenService {

    private final QuickMatchService quickMatches;
    private final PlayerService players;
    private final DuelPlayerService duelPlayers;
    private final TopicItemService topics;

    public QuickMatchScreen of(PlayerIdentifier me, QuickMatchIdentifier id) {
        QuickMatch quickMatch = quickMatches.find(id).filter(it -> it.getPlayer().pointsTo(me)).orElseThrow(QuickMatchNotFound::new);
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        TopicItem topic = null;
        if (quickMatch.getTopic() != null) {
            TopicIdentifier chosen = quickMatch.getTopic().getId();
            topic = topics.byId(List.of(chosen), language).get(chosen);
        }
        DuelPlayerCard opponent = null;
        if (quickMatch.getOpponent() != null) {
            PlayerIdentifier other = quickMatch.getOpponent().getId();
            opponent = duelPlayers.cards(List.of(other)).get(other);
        }
        return new QuickMatchScreen(id, topic, opponent, quickMatch.getRoom() == null ? null : quickMatch.getRoom().getId());
    }
}
