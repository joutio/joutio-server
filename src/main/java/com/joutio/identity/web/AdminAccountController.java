package com.joutio.identity.web;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.ModerationNote;
import com.joutio.identity.valueobject.ModerationTerm;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.ReinstatementReason;
import com.joutio.identity.valueobject.SuspensionReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Les décisions du staff sur un compte : une durée, jamais un instant, et {@code by} est le staff connecté. */
@RestController
@RequestMapping("/api/admin/users/{userId}")
@RequiredArgsConstructor
class AdminAccountController {

    private final AccountService accounts;

    @PutMapping("/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void suspend(@RequestAttribute("me") AccountIdentifier me, @PathVariable AccountIdentifier userId,
                 @Valid @RequestBody SuspendUserRequest request) {
        Integer hours = request.durationHours();
        accounts.suspend(userId, request.reason(), note(request.note()), hours == null ? null : new ModerationTerm(Duration.ofHours(hours)), me);
    }

    @PutMapping("/reinstatement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reinstate(@RequestAttribute("me") AccountIdentifier me, @PathVariable AccountIdentifier userId,
                   @Valid @RequestBody ReinstateUserRequest request) {
        accounts.reinstate(userId, ReinstatementReason.MANUAL, note(request.note()), me);
    }

    /** Définitif : chaque module efface ou rend anonyme ce qu'il possède. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute("me") AccountIdentifier me, @PathVariable AccountIdentifier userId) {
        accounts.deleteBy(userId, me);
    }

    @PutMapping("/premium")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void grantPremium(@RequestAttribute("me") AccountIdentifier me, @PathVariable AccountIdentifier userId,
                      @Valid @RequestBody GrantPremiumRequest request) {
        Integer days = request.durationDays();
        accounts.grantPremium(userId, PremiumSource.MANUAL, days == null ? null : new ModerationTerm(Duration.ofDays(days)), me);
    }

    @PutMapping("/premium/revocation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdrawPremium(@RequestAttribute("me") AccountIdentifier me, @PathVariable AccountIdentifier userId,
                         @Valid @RequestBody RevokePremiumRequest request) {
        accounts.revokePremium(userId, note(request.note()), me);
    }

    private static @Nullable ModerationNote note(@Nullable String note) {
        return note == null || note.isBlank() ? null : new ModerationNote(note);
    }

    record SuspendUserRequest(@NotNull SuspensionReason reason, @Nullable @Size(max = 500) String note, @Nullable Integer durationHours) {}

    record ReinstateUserRequest(@Nullable @Size(max = 500) String note) {}

    record GrantPremiumRequest(@Nullable Integer durationDays) {}

    record RevokePremiumRequest(@Nullable @Size(max = 500) String note) {}
}
