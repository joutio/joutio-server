package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.service.GameService;
import com.joutio.matchmaking.aggregate.Challenge;
import com.joutio.matchmaking.aggregate.QuickMatch;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.matchmaking.service.QuickMatchService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.moderation.service.QuestionReportService;
import com.joutio.notification.service.NotificationService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.SeekerCard;
import com.joutio.screen.view.ShellScreen;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.Requester;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

/** La coque. Une ligne dont le joueur ou le sujet a disparu n'est pas montrée. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ShellScreenService {

    private final NotificationService notifications;
    private final ChallengeService challenges;
    private final RoomService rooms;
    private final MatchmakingService matchmakings;
    private final QuickMatchService quickMatches;
    private final GameService games;
    private final PlayerService players;
    private final PlayerCardService cards;
    private final SeekerCardService seekers;
    private final TopicItemService topics;
    private final TopicService memberships;
    private final QuestionService questions;
    private final QuestionReportService reports;

    public ShellScreen shell(PlayerIdentifier me) {
        long received = challenges.received(me, PageRequest.of(0, 1)).getTotalElements();
        long waiting = rooms.waiting(me).stream().filter(room -> room.getOrigin().challenge()).count();
        Optional<Challenge> rematch = challenges.latestRematch(me);
        List<Game> active = games.inProgress(me);
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        Map<PlayerIdentifier, PlayerCard> others = cards.of(Stream.concat(
                        rematch.stream().map(challenge -> challenge.getIssuer().getId()),
                        active.stream().filter(game -> game.getBot() == null).map(game -> opponent(game, me)))
                .distinct()
                .toList());
        Map<TopicIdentifier, TopicItem> rematched = topics.byId(rematch.stream().map(challenge -> challenge.getTopic().getId()).toList(), language);
        return new ShellScreen(
                Math.toIntExact(notifications.unread(me)),
                received + waiting,
                moderation(me),
                rematch.map(challenge -> incoming(challenge, others, rematched)).orElse(null),
                active.stream()
                        .filter(game -> game.getBot() != null || others.containsKey(opponent(game, me)))
                        .map(game -> new ShellScreen.ActiveGame(
                                game.getId(),
                                TopicItem.of(game.playedTopic(), language),
                                game.getBot() != null ? null : others.get(opponent(game, me)),
                                game.getCreatedAt()))
                        .toList(),
                matchmakings.waiting(),
                quickMatch(me, language));
    }

    private ShellScreen.OwnQuickMatch quickMatch(PlayerIdentifier me, Language language) {
        SeekerCard card = seekers.own(me, language).orElse(null);
        QuickMatch open = quickMatches.of(me).orElse(null);
        if (open == null) {
            return new ShellScreen.OwnQuickMatch(card, null, null, null);
        }
        TopicItem topic = open.getTopic() == null ? null : topics.byId(List.of(open.getTopic().getId()), language).get(open.getTopic().getId());
        return new ShellScreen.OwnQuickMatch(card, open.getId(), topic, open.getAvailability());
    }

    /** La somme des « À traiter » de l'atelier ; rien n'est compté pour qui ne gère aucun sujet. */
    private long moderation(PlayerIdentifier me) {
        List<Topic> member = memberships.memberships(me, Pageable.unpaged()).getContent();
        if (member.isEmpty()) {
            return 0;
        }
        Requester by = memberships.requester(me);
        List<TopicIdentifier> managed = member.stream().filter(topic -> topic.managedBy(by)).map(Topic::getId).toList();
        return managed.isEmpty() ? 0 : questions.pending(managed) + reports.openCount(managed);
    }

    private static ShellScreen.IncomingRematch incoming(Challenge challenge, Map<PlayerIdentifier, PlayerCard> players,
                                                        Map<TopicIdentifier, TopicItem> topics) {
        PlayerCard challenger = players.get(challenge.getIssuer().getId());
        TopicItem topic = topics.get(challenge.getTopic().getId());
        return Objects.isNull(challenger) || Objects.isNull(topic)
                ? null
                : new ShellScreen.IncomingRematch(challenge.getId(), challenger, topic, challenge.getExpiresAt());
    }

    private static PlayerIdentifier opponent(Game game, PlayerIdentifier me) {
        return game.players().get(game.seatOf(me).other().ordinal());
    }
}
