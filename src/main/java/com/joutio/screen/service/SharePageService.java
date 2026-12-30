package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.configuration.ShareProperties;
import com.joutio.screen.view.SharePage;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les aperçus des liens de partage. Ce qui n'est pas public (compte supprimé ou suspendu, sujet non publié, identifiant
 * inconnu) sert la page générique.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SharePageService {

    private static final String TAGLINE = "Joutio, le jeu de duels de culture générale.";
    private static final Pattern UUID_FORM = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final AccountService accounts;
    private final PlayerService players;
    private final TopicService topics;
    private final RoomService rooms;
    private final ShareProperties share;

    public SharePage profile(String playerId) {
        return uuid(playerId)
                .map(PlayerIdentifier::new)
                .filter(this::visible)
                .flatMap(players::find)
                .map(player -> new SharePage(
                        player.getPseudonym().pseudonym() + " te défie sur Joutio",
                        player.getBio() == null || player.getBio().bio().isBlank()
                                ? "Rejoins " + player.getPseudonym().pseudonym() + " sur " + TAGLINE
                                : player.getBio().bio(),
                        image(player.getBanner() == null ? null : player.getBanner().bannerUrl()),
                        "/players/" + playerId))
                .orElseGet(() -> generic("/"));
    }

    public SharePage topic(String topicId) {
        return uuid(topicId)
                .map(TopicIdentifier::new)
                .flatMap(topics::find)
                .filter(Topic::published)
                .map(topic -> new SharePage(
                        topic.name(Language.FR) + " sur Joutio : viens me défier !",
                        Optional.ofNullable(topic.getDescriptions().get(Language.FR)).map(description -> description.description()).orElse(TAGLINE),
                        image(topic.getBannerUrl()),
                        "/topics/" + topicId))
                .orElseGet(() -> generic("/topics"));
    }

    /** L'invitation tant que le salon attend ses joueurs. */
    public SharePage room(String roomId) {
        boolean waiting = uuid(roomId).map(RoomIdentifier::new).flatMap(rooms::find).filter(Room::waiting).isPresent();
        return new SharePage(
                waiting ? "Un défi t'attend sur Joutio" : "Salon expiré ou introuvable",
                waiting
                        ? "Rejoins le salon et affronte ton adversaire en direct."
                        : "Ce salon n'est plus disponible. Lance un nouveau duel sur Joutio.",
                share.defaultImage(),
                "/join/" + roomId);
    }

    private boolean visible(PlayerIdentifier player) {
        AccountIdentifier account = new AccountIdentifier(player.id());
        return accounts.find(account).isPresent() && accounts.suspension(account).isEmpty();
    }

    private SharePage generic(String appPath) {
        return new SharePage("Joutio", "Défie tes amis en duels de culture générale.", share.defaultImage(), appPath);
    }

    private String image(@Nullable String url) {
        return Objects.isNull(url) || url.isBlank() ? share.defaultImage() : url;
    }

    private static Optional<UUID> uuid(String id) {
        return UUID_FORM.matcher(id).matches() ? Optional.of(UUID.fromString(id)) : Optional.empty();
    }
}
