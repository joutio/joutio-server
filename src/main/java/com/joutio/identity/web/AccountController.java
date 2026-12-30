package com.joutio.identity.web;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.service.EmailCodeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class AccountController {

    record UpdateBirthDateRequest(@NotNull LocalDate birthDate) {}

    record ConfirmAccountDeletionRequest(@NotBlank String code) {}

    private final AccountService accounts;
    private final EmailCodeService codes;

    @PutMapping("/api/me/account/birth-date")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void birthDate(@RequestAttribute("me") AccountIdentifier me, @Valid @RequestBody UpdateBirthDateRequest request) {
        accounts.updateBirthDate(me, request.birthDate());
    }

    @PostMapping("/api/me/deletion-code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestDeletionCode(@RequestAttribute("me") AccountIdentifier me) {
        codes.requestDeletion(me);
    }

    @PostMapping("/api/me/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute("me") AccountIdentifier me, @Valid @RequestBody ConfirmAccountDeletionRequest request) {
        codes.delete(me, request.code());
    }
}
