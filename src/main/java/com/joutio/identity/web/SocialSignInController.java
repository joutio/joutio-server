package com.joutio.identity.web;

import com.joutio.identity.configuration.IdentityProperties;
import com.joutio.identity.service.FacebookTokenService;
import com.joutio.identity.service.GoogleTokenService;
import com.joutio.identity.service.MobileTokenService;
import com.joutio.identity.service.SocialSignInService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SignInChannel;
import com.joutio.identity.valueobject.SignInStep;
import com.joutio.identity.valueobject.SocialProvider;
import com.joutio.shared.exception.Problem;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Google et Facebook. Sur le web, le navigateur part chez le fournisseur et revient ici, puis repart vers l'app (ou vers l'outil
 * qui a ouvert la page de connexion). L'app mobile remet le jeton de son SDK et reçoit les siens.
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class SocialSignInController implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    record LoginWithGoogleRequest(@NotBlank String idToken) {}

    record LoginWithFacebookRequest(@Nullable String idToken, @Nullable String nonce, @Nullable String accessToken) {}

    private final SocialSignInService social;
    private final GoogleTokenService google;
    private final FacebookTokenService facebook;
    private final MobileTokenService mobileTokens;
    private final WebSession session;
    private final IdentityProperties identity;

    @GetMapping("/web/start-google-login")
    ResponseEntity<Void> startGoogle() {
        return redirect("/oauth2/authorization/google");
    }

    @GetMapping("/web/start-facebook-login")
    ResponseEntity<Void> startFacebook() {
        return redirect("/oauth2/authorization/facebook");
    }

    @PostMapping("/mobile/login-with-google")
    SignInResponse withGoogle(@Valid @RequestBody LoginWithGoogleRequest request) {
        return mobile(google.verify(request.idToken()), SocialProvider.GOOGLE);
    }

    @PostMapping("/mobile/login-with-facebook")
    SignInResponse withFacebook(@RequestBody LoginWithFacebookRequest request) {
        return mobile(facebook.verify(request.idToken(), request.nonce(), request.accessToken()), SocialProvider.FACEBOOK);
    }

    @Override
    public void onAuthenticationSuccess(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull Authentication authentication) throws IOException {
        boolean tool = ToolSignInController.consumeSocialLogin(request);
        OAuth2AuthenticationToken provided = (OAuth2AuthenticationToken) authentication;
        String email = provided.getPrincipal().getAttribute("email");
        SocialProvider provider = SocialProvider.valueOf(provided.getAuthorizedClientRegistrationId().toUpperCase(Locale.ROOT));
        // Seul le compte Joutio ouvre une session : celle du fournisseur ne reste pas.
        SecurityContextHolder.clearContext();
        // Google peut remettre une adresse qu'il n'a pas vérifiée : elle ne prouve rien.
        if (email == null || provider == SocialProvider.GOOGLE && !verified(provided)) {
            refuse(response, tool, "oauth2");
            return;
        }
        try {
            if (tool) {
                session.open(social.enterTool(new Email(email), provider));
                response.sendRedirect("/sign-in/continue");
                return;
            }
            SignInStep step = social.enter(new Email(email), provider, SignInChannel.WEB);
            if (step.granted()) {
                session.open(step.account());
                response.sendRedirect(identity.webUrl() + "/login?social=success");
                return;
            }
            session.close();
            response.sendRedirect(identity.webUrl() + "/login?social=success&signInId=" + step.signIn().id());
        } catch (Problem refused) {
            boolean suspended = refused.getStatusCode().isSameCodeAs(HttpStatus.FORBIDDEN);
            refuse(response, tool, suspended ? "account_suspended" : "oauth2");
        }
    }

    @Override
    public void onAuthenticationFailure(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, AuthenticationException failure) throws IOException {
        log.warn("Social sign-in failed: {}", failure.getMessage());
        refuse(response, ToolSignInController.consumeSocialLogin(request), "oauth2");
    }

    private static boolean verified(OAuth2AuthenticationToken provided) {
        Object verified = provided.getPrincipal().getAttribute("email_verified");
        return verified != null && Boolean.parseBoolean(verified.toString());
    }

    /** La session ouverte par le fournisseur est détruite avec le refus. */
    private void refuse(HttpServletResponse response, boolean tool, String reason) throws IOException {
        session.close();
        response.sendRedirect(tool ? "/sign-in?error=" + reason : identity.webUrl() + "/login?error");
    }

    private SignInResponse mobile(Email email, SocialProvider provider) {
        SignInStep step = social.enter(email, provider, SignInChannel.MOBILE);
        return SignInResponse.of(step, step.granted() ? SignInResponse.Tokens.of(mobileTokens.issue(step.account())) : null);
    }

    private static ResponseEntity<Void> redirect(String target) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(target)).build();
    }
}
