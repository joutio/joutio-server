package com.joutio.identity.configuration;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.service.SignInService;
import com.joutio.identity.valueobject.RequiredAction;
import com.joutio.shared.exception.Problem;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

/**
 * Refuse un jeton, renouvellement compris, à qui ne pourrait plus se connecter : {@code invalid_grant}, ou {@code interaction_required}.
 * Un outil n'a pas d'action à faire, mais ne sert que le staff : {@code invalid_grant} pour tout autre compte.
 */
@RequiredArgsConstructor
class SignInTokenGenerator implements OAuth2TokenGenerator<OAuth2Token> {

    private final OAuth2TokenGenerator<? extends OAuth2Token> tokens;
    private final SignInService signIns;
    private final AccountService accounts;

    @Override
    public @Nullable OAuth2Token generate(OAuth2TokenContext context) {
        AccountIdentifier account = new AccountIdentifier(UUID.fromString(context.getPrincipal().getName()));
        List<RequiredAction> missing = missing(account);
        if (ToolSignInEntryPoint.TOOLS.contains(context.getRegisteredClient().getClientId())) {
            if (accounts.find(account).filter(Account::isStaff).isEmpty()) {
                throw new OAuth2AuthenticationException(new OAuth2Error("invalid_grant", "account_not_staff", null));
            }
        } else if (!missing.isEmpty()) {
            throw new OAuth2AuthenticationException(new OAuth2Error("interaction_required", "Required actions are pending", null));
        }
        return tokens.generate(context);
    }

    private List<RequiredAction> missing(AccountIdentifier account) {
        try {
            return signIns.missing(account);
        } catch (Problem refused) {
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_grant", "account_suspended", null));
        }
    }
}
