package com.joutio.identity.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import com.joutio.shared.exception.Problem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClientException;

/** Ce qu'on confirme par un code reçu par e-mail : se connecter, supprimer son compte. Sans transaction autour de l'envoi. */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailCodeService {

    private final OneTimeCodeService codes;
    private final AccountService accounts;
    private final MailService mails;

    /** Répond pareil dans tous les cas : on n'apprend pas si une adresse a un compte. */
    public void requestSignIn(Email email) {
        // Personne ne se connecte avec le compte du système : son adresse ne reçoit rien.
        if (accounts.find(AccountIdentifier.SYSTEM).map(Account::getEmail).filter(email::equals).isEmpty()) {
            send(email, CodePurpose.SIGN_IN);
        }
    }

    /** Le compte de cette adresse, créé à la première connexion. */
    public AccountIdentifier signIn(Email email, String code) {
        if (!codes.redeem(email, CodePurpose.SIGN_IN, code)) {
            throw new Problem(HttpStatus.UNAUTHORIZED, "urn:joutio:auth:invalidLoginCode", "This code is wrong, expired or already used");
        }
        return accounts.enter(email, null);
    }

    public void requestDeletion(AccountIdentifier account) {
        accounts.find(account).ifPresent(it -> send(it.getEmail(), CodePurpose.ACCOUNT_DELETION));
    }

    public void delete(AccountIdentifier account, String code) {
        accounts.find(account).ifPresent(it -> {
            if (!codes.redeem(it.getEmail(), CodePurpose.ACCOUNT_DELETION, code)) {
                throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:account:invalidDeletionCode", "This code is wrong, expired or already used");
            }
            accounts.delete(account);
        });
    }

    private void send(Email email, CodePurpose purpose) {
        codes.issue(email, purpose).filter(code -> !codes.loadTest(email)).ifPresent(code -> {
            try {
                mails.sendCode(email, purpose, code);
            } catch (RestClientException notSent) {
                log.error("The code was not sent", notSent);
                codes.forget(email, purpose);
            }
        });
    }
}
