package com.joutio.player.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.spi.ImageUsage;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.repository.Players;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Les bannières de profil. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
class PlayerImageUsageService implements ImageUsage {

    private final Players players;

    @Override
    public Collection<String> used(Collection<String> urls) {
        return players.bannersAmong(urls);
    }

    @Override
    public Collection<String> shownWithout(Collection<String> urls, AccountIdentifier leaving) {
        return players.bannersAmong(urls, new PlayerIdentifier(leaving.id()));
    }
}
