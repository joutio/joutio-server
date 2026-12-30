package com.joutio.identity.web;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.EmailCodeService;
import com.joutio.identity.service.SignInService;
import com.joutio.identity.valueobject.Email;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * La page de connexion des outils d'exploitation (Grafana, ArgoCD) : un code par e-mail ou Google, sans les actions
 * d'un joueur, puis la demande d'autorisation de l'outil reprend.
 */
@RestController
@RequiredArgsConstructor
class ToolSignInController {

    private static final Resource PAGE = new ClassPathResource("sign-in/index.html");
    /** La connexion Google en cours a été lancée par cette page, pas par l'app. */
    private static final String SOCIAL_LOGIN = ToolSignInController.class.getName() + ".social";

    private final EmailCodeService codes;
    private final SignInService signIns;
    private final WebSession session;
    private final RequestCache requests = new HttpSessionRequestCache();

    @GetMapping("/sign-in")
    ResponseEntity<Resource> page() {
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).cacheControl(CacheControl.noStore()).body(PAGE);
    }

    /** La demande d'autorisation gardée en session ; page ouverte directement, elle annonce seulement la connexion. */
    @GetMapping("/sign-in/continue")
    ResponseEntity<Void> resume(HttpServletRequest request, HttpServletResponse response) {
        SavedRequest saved = requests.getRequest(request, response);
        if (saved == null) {
            return redirect("/sign-in?signedIn");
        }
        requests.removeRequest(request, response);
        return redirect(saved.getRedirectUrl());
    }

    @GetMapping("/sign-in/google")
    ResponseEntity<Void> google(HttpServletRequest request) {
        request.getSession().setAttribute(SOCIAL_LOGIN, Boolean.TRUE);
        return redirect("/oauth2/authorization/google");
    }

    @PostMapping("/api/auth/tools/login-with-code")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withCode(@Valid @RequestBody SignInController.LoginWithCodeRequest request) {
        AccountIdentifier account = codes.signIn(new Email(request.email()), request.code());
        signIns.admit(account);
        session.open(account);
    }

    /** Vrai une seule fois : au retour de Google. */
    static boolean consumeSocialLogin(HttpServletRequest request) {
        HttpSession current = request.getSession(false);
        if (current == null || current.getAttribute(SOCIAL_LOGIN) == null) {
            return false;
        }
        current.removeAttribute(SOCIAL_LOGIN);
        return true;
    }

    private static ResponseEntity<Void> redirect(String target) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(target)).build();
    }
}
