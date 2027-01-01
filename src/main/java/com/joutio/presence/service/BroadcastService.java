package com.joutio.presence.service;

import com.joutio.presence.valueobject.BroadcastQueue;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.messaging.simp.SimpMessagingTemplate;

/** Remet un message à tous les appareils connectés, au plus une fois. */
@Service
@RequiredArgsConstructor
public class BroadcastService {

    private final SimpMessagingTemplate messages;

    public void send(BroadcastQueue queue, Object message) {
        messages.convertAndSend(queue.address(), message);
    }
}
