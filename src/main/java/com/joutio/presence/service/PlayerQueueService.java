package com.joutio.presence.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.valueobject.PlayerQueue;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.messaging.simp.SimpMessagingTemplate;

/** Remet un message à tous les appareils connectés d'un joueur, au plus une fois. */
@Service
@RequiredArgsConstructor
public class PlayerQueueService {

    private final SimpMessagingTemplate messages;

    public void send(PlayerIdentifier player, PlayerQueue queue, Object message) {
        messages.convertAndSend(queue.address(player), message);
    }
}
