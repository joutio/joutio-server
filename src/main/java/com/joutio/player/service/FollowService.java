package com.joutio.player.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.aggregate.Follow;
import com.joutio.player.event.BlockEvent.PlayerBlocked;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.repository.Follows;
import com.joutio.shared.exception.Problem;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class FollowService {

    private final Follows follows;
    private final BlockService blocks;
    private final Clock clock;

    public void follow(PlayerIdentifier follower, PlayerIdentifier followed) {
        if (find(follower, followed).isPresent()) {
            return;
        }
        if (blocks.between(follower, followed)) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:player:unavailable", "This action is not available with this player");
        }
        follows.save(new Follow(follower, followed, clock.instant()));
    }

    public void unfollow(PlayerIdentifier follower, PlayerIdentifier followed) {
        find(follower, followed).ifPresent(follow -> follows.delete(follow.end()));
    }

    @Transactional(readOnly = true)
    public boolean follows(PlayerIdentifier follower, PlayerIdentifier followed) {
        return find(follower, followed).isPresent();
    }

    /** Ceux qu'il suit, dont le pseudonyme contient ce texte ; tous sans texte. */
    @Transactional(readOnly = true)
    public Page<Follow> followedBy(PlayerIdentifier player, String text, Pageable page) {
        return text.isBlank() ? follows.findByFollower(Association.forId(player), page)
                : follows.followedNamed(Association.forId(player), text.strip(), page);
    }

    /** Tous ceux qu'il suit. */
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> followedBy(PlayerIdentifier player) {
        return follows.findByFollower(Association.forId(player)).stream().map(follow -> follow.getFollowed().getId()).toList();
    }

    /** Ceux qui le suivent, dont le pseudonyme contient ce texte ; tous sans texte. */
    @Transactional(readOnly = true)
    public Page<Follow> followersOf(PlayerIdentifier player, String text, Pageable page) {
        return text.isBlank() ? follows.findByFollowed(Association.forId(player), page)
                : follows.followersNamed(Association.forId(player), text.strip(), page);
    }

    /** Tous ceux qui le suivent. */
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> followersOf(PlayerIdentifier player) {
        return follows.findByFollowed(Association.forId(player)).stream().map(follow -> follow.getFollower().getId()).toList();
    }

    @Transactional(readOnly = true)
    public long followers(PlayerIdentifier player) {
        return follows.countByFollowed(Association.forId(player));
    }

    @Transactional(readOnly = true)
    public long following(PlayerIdentifier player) {
        return follows.countByFollower(Association.forId(player));
    }

    /** Bloquer quelqu'un met fin aux suivis entre eux, dans les deux sens et dans la même transaction. */
    @DomainEventHandler
    void on(PlayerBlocked event) {
        unfollow(event.blocker(), event.blocked());
        unfollow(event.blocked(), event.blocker());
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        follows.deleteAllOf(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    private Optional<Follow> find(PlayerIdentifier follower, PlayerIdentifier followed) {
        return follows.findByFollowerAndFollowed(Association.forId(follower), Association.forId(followed));
    }
}
