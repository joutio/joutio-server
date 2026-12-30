package com.joutio.identity.service;

import com.joutio.identity.event.AccountEvent;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.shared.exception.Problem;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.transaction.annotation.Transactional;

/** Les jetons de renouvellement en cours : se déconnecter, reprendre une connexion, tout fermer. */
@Service
@Transactional
@RequiredArgsConstructor
public class RefreshTokenService {

    private final OAuth2AuthorizationService authorizations;
    private final JdbcClient jdbc;
    private final AccountService accounts;

    public void revoke(String refreshToken) {
        find(refreshToken).ifPresent(authorization -> {
            authorizations.remove(authorization);
            accounts.signOut(new AccountIdentifier(UUID.fromString(authorization.getPrincipalName())));
        });
    }

    /** Une app mobile dont le jeton ne se renouvelle plus, parce qu'il reste une action à faire, l'échange contre une nouvelle connexion. */
    public AccountIdentifier exchange(String refreshToken) {
        OAuth2Authorization authorization = find(refreshToken)
                .filter(it -> it.getRegisteredClientId().equals(MobileTokenService.CLIENT) && it.getRefreshToken().isActive())
                .orElseThrow(() -> new Problem(HttpStatus.UNAUTHORIZED, "urn:joutio:auth:oauth2Error", "This session is over"));
        authorizations.remove(authorization);
        return new AccountIdentifier(UUID.fromString(authorization.getPrincipalName()));
    }

    @DomainEventHandler
    void on(AccountSuspended event) {
        revokeAll(event);
    }

    @DomainEventHandler
    void on(AccountDeleted event) {
        revokeAll(event);
    }

    /** Spring Security ne sait pas retrouver les autorisations d'un compte : on les efface dans sa table. */
    private void revokeAll(AccountEvent event) {
        jdbc.sql("delete from oauth2_authorization where principal_name = ?").param(event.account().id().toString()).update();
    }

    private Optional<OAuth2Authorization> find(String refreshToken) {
        return Optional.ofNullable(authorizations.findByToken(refreshToken, OAuth2TokenType.REFRESH_TOKEN));
    }
}
