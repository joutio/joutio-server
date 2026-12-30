package com.joutio.player.repository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Collection;
import java.util.List;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Limit;
import org.jmolecules.ddd.integration.AssociationResolver;
import org.springframework.data.jpa.repository.Query;

public interface Players extends Repository<Player, PlayerIdentifier>, AssociationResolver<Player, PlayerIdentifier>, JpaSpecificationExecutor<Player> {

    Player save(Player player);

    void delete(Player player);

    List<Player> findByIdIn(Collection<PlayerIdentifier> ids);

    @Query("select p.id from Player p where p.country.country = :country")
    List<PlayerIdentifier> from(String country);

    /** Les joueurs dont le pseudonyme commence ainsi, sans casse. */
    List<Player> findByPseudonymPseudonymStartingWithIgnoreCaseAndIdNotInOrderByPseudonymPseudonym(String prefix, Collection<PlayerIdentifier> excluded, Limit limit);

    List<Player> findByBannerBannerUrlIn(Collection<String> urls);

    @Query("select p.banner.bannerUrl from Player p where p.banner.bannerUrl in :urls")
    List<String> bannersAmong(Collection<String> urls);

    /** Sans celle de ce joueur. */
    @Query("select p.banner.bannerUrl from Player p where p.banner.bannerUrl in :urls and p.id <> :except")
    List<String> bannersAmong(Collection<String> urls, PlayerIdentifier except);

    /** L'écriture de {@code upper} est celle de l'index unique. */
    @Query("select count(p) > 0 from Player p where upper(p.pseudonym.pseudonym) = upper(:pseudonym) and p.id <> :except")
    boolean taken(String pseudonym, PlayerIdentifier except);
}
