package com.joutio.identity.web;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SignInIdentifier;
import com.joutio.identity.valueobject.RequiredAction;
import com.joutio.identity.valueobject.SignInStep;
import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;

/** L'état d'une connexion ; {@code tokens} seulement pour l'app mobile, une fois la connexion accordée. */
record SignInResponse(Status status, AccountIdentifier userId, String email, @Nullable SignInIdentifier signInId, List<RequiredAction> actions,
                      @Nullable String termsVersion, @Nullable Tokens tokens) {

    enum Status {GRANTED, ACTIONS_REQUIRED}

    record Tokens(String accessToken, String refreshToken, String tokenType, long expiresIn) {

        static Tokens of(OAuth2Authorization authorization) {
            OAuth2AccessToken access = authorization.getAccessToken().getToken();
            return new Tokens(access.getTokenValue(), authorization.getRefreshToken().getToken().getTokenValue(), access.getTokenType().getValue(),
                    Duration.between(access.getIssuedAt(), access.getExpiresAt()).toSeconds());
        }
    }

    static SignInResponse of(SignInStep step, @Nullable Tokens tokens) {
        return new SignInResponse(step.granted() ? Status.GRANTED : Status.ACTIONS_REQUIRED, step.account(), step.email().email(), step.signIn(), step.actions(),
                step.termsVersion() == null ? null : step.termsVersion().termsVersion(), tokens);
    }
}
