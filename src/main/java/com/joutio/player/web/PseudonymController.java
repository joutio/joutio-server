package com.joutio.player.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.Pseudonym;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** Pendant la saisie : la forme est-elle bonne, le pseudonyme est-il libre ? Le sien l'est toujours. */
@RestController
@RequiredArgsConstructor
class PseudonymController {

    record PseudonymAvailability(String pseudonym, boolean valid, boolean available) {}

    private final PlayerService players;

    @GetMapping("/api/pseudonyms/{pseudonym}/availability")
    PseudonymAvailability availability(@RequestAttribute PlayerIdentifier me, @PathVariable String pseudonym) {
        boolean valid = Pseudonym.valid(pseudonym);
        return new PseudonymAvailability(pseudonym, valid, valid && !players.taken(new Pseudonym(pseudonym), me));
    }
}
