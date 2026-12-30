package com.joutio.identity.web;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SignInIdentifier;
import com.joutio.identity.service.EmailCodeService;
import com.joutio.identity.service.MobileTokenService;
import com.joutio.identity.service.RefreshTokenService;
import com.joutio.identity.service.SignInService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SignInChannel;
import com.joutio.identity.valueobject.SignInStep;
import com.joutio.identity.valueobject.TermsVersion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.security.Principal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Se connecter. Une fois la connexion accordée, l'app mobile reçoit ses jetons ; l'app web reçoit une session, puis ses jetons par {@code /oauth2/authorize}. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class SignInController {

    record RequestLoginCodeRequest(@NotNull String email) {}

    record LoginWithCodeRequest(@NotNull String email, @NotNull @Pattern(regexp = "\\d{6}") String code) {}

    record GiveBirthDateRequest(@NotNull LocalDate birthDate) {}

    record AcceptTermsRequest(@NotNull String version) {}

    record ResumeRequest(@NotBlank String refreshToken) {}

    record LogoutRequest(@Nullable String refreshToken) {}

    private final EmailCodeService codes;
    private final SignInService signIns;
    private final RefreshTokenService refreshTokens;
    private final MobileTokenService mobileTokens;
    private final WebSession session;

    @PostMapping("/{channel}/request-login-code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestCode(@Valid @RequestBody RequestLoginCodeRequest request) {
        codes.requestSignIn(new Email(request.email()));
    }

    @PostMapping("/{channel}/login-with-code")
    SignInResponse withCode(@PathVariable SignInChannel channel, @Valid @RequestBody LoginWithCodeRequest request) {
        return answer(signIns.start(codes.signIn(new Email(request.email()), request.code()), channel), channel);
    }

    @GetMapping("/{channel}/sign-ins/{signInId}")
    SignInResponse current(@PathVariable SignInChannel channel, @PathVariable SignInIdentifier signInId) {
        return answer(signIns.current(signInId, channel), channel);
    }

    @PutMapping("/{channel}/sign-ins/{signInId}/birth-date")
    SignInResponse birthDate(@PathVariable SignInChannel channel, @PathVariable SignInIdentifier signInId, @Valid @RequestBody GiveBirthDateRequest request) {
        return answer(signIns.giveBirthDate(signInId, channel, request.birthDate()), channel);
    }

    @PutMapping("/{channel}/sign-ins/{signInId}/terms")
    SignInResponse terms(@PathVariable SignInChannel channel, @PathVariable SignInIdentifier signInId, @Valid @RequestBody AcceptTermsRequest request) {
        return answer(signIns.acceptTerms(signInId, channel, new TermsVersion(request.version())), channel);
    }

    @PostMapping("/web/resume")
    SignInResponse resumeWeb(Principal player) {
        return answer(signIns.start(new AccountIdentifier(UUID.fromString(player.getName())), SignInChannel.WEB), SignInChannel.WEB);
    }

    @PostMapping("/mobile/resume")
    SignInResponse resumeMobile(@Valid @RequestBody ResumeRequest request) {
        return answer(signIns.start(refreshTokens.exchange(request.refreshToken()), SignInChannel.MOBILE), SignInChannel.MOBILE);
    }

    @PostMapping("/{channel}/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@RequestBody LogoutRequest request) {
        if (request.refreshToken() != null) {
            refreshTokens.revoke(request.refreshToken());
        }
        session.close();
    }

    private SignInResponse answer(SignInStep step, SignInChannel channel) {
        if (!step.granted()) {
            return SignInResponse.of(step, null);
        }
        if (channel == SignInChannel.MOBILE) {
            return SignInResponse.of(step, SignInResponse.Tokens.of(mobileTokens.issue(step.account())));
        }
        session.open(step.account());
        return SignInResponse.of(step, null);
    }
}
