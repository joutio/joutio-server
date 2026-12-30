package com.joutio.player.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.valueobject.PlayerFilter;
import org.springframework.data.domain.Sort;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.function.Function;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountRegistered;
import com.joutio.media.service.MediaService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.repository.Players;
import com.joutio.player.valueobject.Banner;
import com.joutio.player.valueobject.Bio;
import com.joutio.player.valueobject.Country;
import com.joutio.player.valueobject.Pseudonym;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class PlayerService {

    private final Players players;
    private final MediaService media;

    /** Deux joueurs qui prennent le même pseudonyme ensemble : l'index unique refuse le second, qui recommence et le trouve pris. */
    public void updatePseudonym(PlayerIdentifier id, Pseudonym pseudonym) {
        if (taken(pseudonym, id)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:pseudonymTaken", "This pseudonym is already used by another player");
        }
        change(id, player -> player.updatePseudonym(pseudonym));
    }

    public void updateBio(PlayerIdentifier id, @Nullable Bio bio) {
        change(id, player -> player.updateBio(bio));
    }

    public void updateCountry(PlayerIdentifier id, @Nullable Country country) {
        change(id, player -> player.updateCountry(country));
    }

    public void updateBanner(PlayerIdentifier id, @Nullable Banner banner) {
        change(id, player -> {
            if (banner != null && !banner.equals(player.getBanner())) {
                media.requireIssued(banner.bannerUrl());
            }
            return player.updateBanner(banner);
        });
    }

    public void updateLanguage(PlayerIdentifier id, Language language) {
        change(id, player -> player.updateLanguage(language));
    }

    public void updateAutoTrain(PlayerIdentifier id, boolean enabled) {
        change(id, player -> player.updateAutoTrain(enabled));
    }

    @Transactional(readOnly = true)
    public Optional<Player> find(PlayerIdentifier id) {
        return players.findById(id);
    }

    @Transactional(readOnly = true)
    public Map<PlayerIdentifier, Player> byId(Collection<PlayerIdentifier> ids) {
        return players.findByIdIn(ids).stream().collect(Collectors.toMap(Player::getId, Function.identity()));
    }

    /** Les joueurs dont la bannière est l'une de ces adresses. */
    @Transactional(readOnly = true)
    public List<Player> withBannerAmong(Collection<String> urls) {
        return players.findByBannerBannerUrlIn(urls);
    }

    /** Par ordre alphabétique. */
    @Transactional(readOnly = true)
    public List<Player> search(PlayerFilter filter, int limit) {
        Sort alphabetical = Sort.by(Sort.Order.asc("pseudonym.pseudonym").ignoreCase());
        return players.findBy(filter.of(), query -> query.sortBy(alphabetical).limit(limit).all());
    }

    /** Les identifiants des joueurs dont le pseudonyme contient ce texte. */
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> named(String text, int limit) {
        return search(new PlayerFilter(text), limit).stream().map(Player::getId).toList();
    }

    /** Parmi ces joueurs, ceux dont le pseudonyme contient ce texte. */
    @Transactional(readOnly = true)
    public Set<PlayerIdentifier> named(String text, Collection<PlayerIdentifier> among) {
        return players.findAll(new PlayerFilter(text).of().and((player, _, _) -> player.get("id").in(among))).stream()
                .map(Player::getId)
                .collect(Collectors.toSet());
    }

    /**
     * Les joueurs d'un pays, pour son classement. L'appelant les repasse en paramètres, et Postgres en accepte 65 535 : au-delà
     * de 60 000 joueurs dans un pays, cette lecture est à revoir.
     */
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> from(Country country) {
        return players.from(country.country());
    }

    @Transactional(readOnly = true)
    public boolean taken(Pseudonym pseudonym, PlayerIdentifier except) {
        return players.taken(pseudonym.pseudonym(), except);
    }

    /** Les joueurs à proposer pour une saisie, hors ceux déjà là. */
    @Transactional(readOnly = true)
    public List<Player> startingWith(String prefix, Collection<PlayerIdentifier> excluded, int limit) {
        return players.findByPseudonymPseudonymStartingWithIgnoreCaseAndIdNotInOrderByPseudonymPseudonym(prefix, excluded, Limit.of(limit));
    }

    /** Le joueur naît avec son compte, sous un pseudonyme libre qu'il pourra changer. */
    @ApplicationModuleListener
    void on(AccountRegistered event) {
        PlayerIdentifier id = new PlayerIdentifier(event.account().id());
        if (players.findById(id).isEmpty()) {
            players.save(new Player(id, event.account().equals(AccountIdentifier.SYSTEM) ? new Pseudonym("JoutioBot") : freePseudonym(id)));
        }
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        players.findById(new PlayerIdentifier(event.account().id())).ifPresent(players::delete);
    }

    private Pseudonym freePseudonym(PlayerIdentifier id) {
        return IntStream.iterate(0, attempt -> attempt + 1).mapToObj(attempt -> Pseudonym.proposedFor(id, attempt))
                .filter(pseudonym -> !taken(pseudonym, id)).findFirst().orElseThrow();
    }

    private void change(PlayerIdentifier id, UnaryOperator<Player> change) {
        players.save(change.apply(players.findById(id).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:profile:notFound", "No profile exists for this player"))));
    }
}
