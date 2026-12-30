package com.joutio.player.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.aggregate.Block;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.repository.Blocks;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class BlockService {

    private final Blocks blocks;
    private final Clock clock;

    public void block(PlayerIdentifier blocker, PlayerIdentifier blocked) {
        if (find(blocker, blocked).isEmpty()) {
            blocks.save(new Block(blocker, blocked, clock.instant()));
        }
    }

    public void unblock(PlayerIdentifier blocker, PlayerIdentifier blocked) {
        find(blocker, blocked).ifPresent(block -> blocks.delete(block.lift()));
    }

    @Transactional(readOnly = true)
    public List<Block> blockedBy(PlayerIdentifier player) {
        return blocks.findByBlockerOrderBySinceDesc(Association.forId(player));
    }

    /** Une page des joueurs qu'il bloque, dans l'ordre demandé. */
    @Transactional(readOnly = true)
    public Page<Block> blockedBy(PlayerIdentifier player, Pageable page) {
        return blocks.findByBlocker(Association.forId(player), page);
    }

    /** Vrai seulement si c'est {@code blocker} qui bloque. */
    @Transactional(readOnly = true)
    public boolean blocks(PlayerIdentifier blocker, PlayerIdentifier blocked) {
        return find(blocker, blocked).isPresent();
    }

    /** Vrai si l'un des deux bloque l'autre : ils ne peuvent ni se suivre, ni se défier. */
    @Transactional(readOnly = true)
    public boolean between(PlayerIdentifier one, PlayerIdentifier other) {
        return blocks.between(Association.forId(one), Association.forId(other));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        blocks.deleteAllOf(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    private Optional<Block> find(PlayerIdentifier blocker, PlayerIdentifier blocked) {
        return blocks.findByBlockerAndBlocked(Association.forId(blocker), Association.forId(blocked));
    }
}
