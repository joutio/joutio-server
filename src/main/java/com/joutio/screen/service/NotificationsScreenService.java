package com.joutio.screen.service;

import com.joutio.notification.aggregate.Notification;
import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.service.NotificationService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.NotificationItem;
import com.joutio.screen.view.NotificationsScreen;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** La boîte de notifications, et la ligne d'un toast. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class NotificationsScreenService {

    private final NotificationService notifications;
    private final PlayerCardService cards;
    private final TopicItemService topics;
    private final PlayerService players;

    public NotificationsScreen notifications(PlayerIdentifier me, int page, int size) {
        Page<Notification> found = notifications.page(me, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        Function<Notification, NotificationItem> item = items(me, found.getContent());
        return new NotificationsScreen(Math.toIntExact(notifications.unread(me)), SearchResponse.of(found, item));
    }

    Optional<NotificationItem> item(PlayerIdentifier me, NotificationIdentifier id) {
        return notifications.find(id).map(it -> items(me, List.of(it)).apply(it));
    }

    /** Les auteurs et les sujets de ces notifications, lus en une fois. */
    private Function<Notification, NotificationItem> items(PlayerIdentifier me, List<Notification> shown) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        Map<PlayerIdentifier, PlayerCard> actors = cards.of(shown.stream()
                .map(Notification::getActor)
                .filter(Objects::nonNull)
                .map(actor -> actor.getId())
                .distinct()
                .toList());
        Map<TopicIdentifier, TopicItem> named = topics.byId(shown.stream()
                .map(Notification::getTopic)
                .filter(Objects::nonNull)
                .map(topic -> topic.getId())
                .distinct()
                .toList(), language);
        return it -> new NotificationItem(
                it.getId(),
                it.getType(),
                it.getActor() == null ? null : actors.get(it.getActor().getId()),
                it.getTopic() == null ? null : named.get(it.getTopic().getId()),
                it.getSource(),
                it.getGame() == null ? null : it.getGame().getId(),
                it.getRoom() == null ? null : it.getRoom().getId(),
                it.getReason(),
                it.getEmote(),
                it.getQuickReply(),
                it.getExpiresAt(),
                it.getReadAt() != null,
                it.getCreatedAt());
    }
}
