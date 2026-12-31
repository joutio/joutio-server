package com.joutio.screen.service;

import com.joutio.chat.aggregate.Chat;
import com.joutio.chat.service.ChatService;
import com.joutio.collection.service.OwnedCosmeticService;
import com.joutio.collection.valueobject.CosmeticType;
import com.joutio.game.aggregate.Game;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.view.ChatItem;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Le fil que montrent le salon et le résultat ; rien quand il n'y a personne à qui parler. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
class ChatItemService {

    private final ChatService chats;
    private final OwnedCosmeticService cosmetics;

    /** Tout joueur connecté lit un salon ; seuls ceux qui y sont assis lisent leur fil. */
    @Nullable ChatItem of(Room room, PlayerIdentifier me) {
        return room.players().contains(me) ? item(chats.of(room), me) : null;
    }

    @Nullable ChatItem of(Game game, PlayerIdentifier me) {
        return item(chats.of(game), me);
    }

    private @Nullable ChatItem item(Optional<Chat> chat, PlayerIdentifier me) {
        return chat.map(it -> ChatItem.of(it, me, chats.status(it, me), cosmetics.usable(me, CosmeticType.EMOTE))).orElse(null);
    }
}
