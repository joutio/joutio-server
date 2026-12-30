package com.joutio.player.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/blocks/{playerId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class BlockController {

    private final BlockService blocks;

    @PutMapping
    void block(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier playerId) {
        blocks.block(me, playerId);
    }

    @DeleteMapping
    void unblock(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier playerId) {
        blocks.unblock(me, playerId);
    }
}
