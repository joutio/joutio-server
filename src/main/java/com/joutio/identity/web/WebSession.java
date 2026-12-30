package com.joutio.identity.web;

import com.joutio.identity.identifier.AccountIdentifier;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

/** La session d'un navigateur, le temps d'obtenir ses jetons par {@code /oauth2/authorize}. */
@Component
@RequiredArgsConstructor
class WebSession {

    private final HttpServletRequest request;
    private final HttpServletResponse response;
    private final HttpSessionSecurityContextRepository contexts = new HttpSessionSecurityContextRepository();
    private final ChangeSessionIdAuthenticationStrategy fixation = new ChangeSessionIdAuthenticationStrategy();

    void open(AccountIdentifier account) {
        var player = UsernamePasswordAuthenticationToken.authenticated(account.id().toString(), null,
                List.of(FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.OTT_AUTHORITY)));
        fixation.onAuthentication(player, request, response);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(player);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }

    void close() {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
