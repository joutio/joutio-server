package com.joutio.progression.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Possession;
import com.joutio.progression.identifier.PossessionIdentifier;
import com.joutio.progression.valueobject.Article;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface Possessions extends Repository<Possession, PossessionIdentifier> {

    Possession save(Possession possession);

    List<Possession> findByPlayer(Association<Player, PlayerIdentifier> player);

    Optional<Possession> findByPlayerAndArticle(Association<Player, PlayerIdentifier> player, Article article);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
