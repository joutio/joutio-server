package com.joutio.screen.service;

import com.joutio.matchmaking.aggregate.Challenge;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.*;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** L'écran Défis. Une ligne dont le joueur ou le sujet a disparu n'est pas montrée. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ChallengesScreenService {

    private final ChallengeService challenges;
    private final RoomService rooms;
    private final PlayerService players;
    private final PlayerCardService cards;
    private final TopicItemService topics;

    public ChallengesScreen of(PlayerIdentifier me, ChallengeSort sort, int page, int size) {
        Page<Challenge> received = challenges.received(me, PageRequest.of(page, size, switch (sort) {
            case EXPIRY -> Sort.by("expiresAt");
            case RECENT -> Sort.by("createdAt").descending();
        }));
        List<Challenge> sent = challenges.sent(me);
        List<Challenge> accepted = challenges.accepted(me);
        List<Room> waiting = rooms.waiting(me).stream()
                .filter(room -> room.getOrigin().challenge() || room.getOrigin() == RoomOrigin.SHARED)
                .sorted(Comparator.comparing(Room::getCreatedAt).reversed())
                .toList();
        List<Challenge> shown = Stream.of(received.getContent(), sent, accepted).flatMap(List::stream).toList();
        Shown read = new Shown(
                me,
                cards.of(Stream.concat(
                        shown.stream().map(challenge -> opponent(challenge, me)),
                        waiting.stream().map(room -> opponent(room, me)).filter(Objects::nonNull)).distinct().toList()),
                topics.byId(Stream.concat(
                        shown.stream().map(challenge -> challenge.getTopic().getId()),
                        waiting.stream().map(room -> room.getTopic().getId())).distinct().toList(),
                        players.find(me).map(Player::getLanguage).orElse(Language.FR)));
        List<ChallengeItem> mine = sent.stream().flatMap(challenge -> read.pending(challenge, true).stream()).toList();
        List<RoomItem> fromChallenges = waiting.stream().filter(room -> room.getOrigin().challenge()).flatMap(room -> read.room(room).stream()).toList();
        List<RoomItem> shared = waiting.stream().filter(room -> room.getOrigin() == RoomOrigin.SHARED).flatMap(room -> read.room(room).stream()).toList();
        SearchResponse<Challenge> shape = SearchResponse.of(received, Function.identity());
        List<ChallengeItem> lines = received.stream().flatMap(challenge -> read.pending(challenge, false).stream()).toList();
        return new ChallengesScreen(
                new ChallengesScreen.Counts(received.getTotalElements(), mine.size(), fromChallenges.size() + shared.size()),
                new SearchResponse<>(lines, shape.pageNumber(), shape.pageSize(), shape.totalElements(), shape.totalPages(), shape.sorts(),
                        shape.first(), shape.last(), lines.isEmpty()),
                mine,
                accepted.stream().flatMap(challenge -> read.accepted(challenge).stream()).toList(),
                fromChallenges,
                shared);
    }

    private static PlayerIdentifier opponent(Challenge challenge, PlayerIdentifier me) {
        return (challenge.getIssuer().pointsTo(me) ? challenge.getOpponent() : challenge.getIssuer()).getId();
    }

    /** Absent d'un salon partagé que personne n'a encore rejoint. */
    private static @Nullable PlayerIdentifier opponent(Room room, PlayerIdentifier me) {
        return room.players().stream().filter(player -> !player.equals(me)).findFirst().orElse(null);
    }

    /** Ce qui a été lu pour les lignes : les autres joueurs et les sujets. */
    private record Shown(PlayerIdentifier me, Map<PlayerIdentifier, PlayerCard> players, Map<TopicIdentifier, TopicItem> topics) {

        Optional<ChallengeItem> pending(Challenge challenge, boolean sent) {
            PlayerCard player = players.get(ChallengesScreenService.opponent(challenge, me));
            TopicItem topic = topics.get(challenge.getTopic().getId());
            if (player == null || topic == null) {
                return Optional.empty();
            }
            return Optional.of(new ChallengeItem(challenge.getId(), player, topic, challenge.getRematchOf() != null,
                    challenge.getCreatedAt(), challenge.getExpiresAt(), sent ? challenge.getRemindableAt() : null));
        }

        Optional<AcceptedChallengeItem> accepted(Challenge challenge) {
            PlayerCard player = players.get(ChallengesScreenService.opponent(challenge, me));
            TopicItem topic = topics.get(challenge.getTopic().getId());
            if (player == null || topic == null) {
                return Optional.empty();
            }
            return Optional.of(new AcceptedChallengeItem(challenge.getId(), player, topic, challenge.getRematchOf() != null,
                    challenge.getIssuer().pointsTo(me), challenge.getStatus(),
                    challenge.getRoom() == null ? null : challenge.getRoom().getId()));
        }

        Optional<RoomItem> room(Room room) {
            PlayerIdentifier other = ChallengesScreenService.opponent(room, me);
            PlayerCard player = other == null ? null : players.get(other);
            TopicItem topic = topics.get(room.getTopic().getId());
            if (topic == null || other != null && player == null) {
                return Optional.empty();
            }
            return Optional.of(new RoomItem(room.getId(), room.getOrigin(), topic, player, room.getExpiresAt()));
        }
    }
}
