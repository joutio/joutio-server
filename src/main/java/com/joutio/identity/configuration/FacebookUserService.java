package com.joutio.identity.configuration;

import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.util.StringUtils;

/** Facebook n'est pas un fournisseur OIDC sur le web : le profil se lit chez lui. Sans e-mail, pas de compte. */
class FacebookUserService extends DefaultOAuth2UserService {

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User user = super.loadUser(request);
        if (!StringUtils.hasText(user.getAttribute("email"))) {
            throw new OAuth2AuthenticationException(new OAuth2Error("email_missing", "Facebook did not provide an email", null));
        }
        return user;
    }
}
