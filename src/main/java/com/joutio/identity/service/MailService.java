package com.joutio.identity.service;

import com.joutio.identity.entity.Suspension;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.valueobject.CodePurpose;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.shared.service.ResendService;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.transaction.annotation.Propagation;

/** Les e-mails du compte : codes et suspension. */
@Service
class MailService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm").withZone(ZoneId.of("Europe/Paris"));

    private final AccountService accounts;
    private final ResendService resend;

    MailService(AccountService accounts, ResendService resend) {
        this.accounts = accounts;
        this.resend = resend;
    }

    void sendCode(Email to, CodePurpose purpose, String code) {
        switch (purpose) {
            case SIGN_IN -> send(to, "Votre code de connexion Joutio", """
                    <h2>Connexion Joutio</h2>
                    <p>Voici votre code de connexion :</p>
                    <p style="font-size:32px;font-weight:bold;letter-spacing:6px">%s</p>
                    <p>Ce code expire dans 10 minutes. Si vous n'êtes pas à l'origine de cette demande, ignorez cet email.</p>
                    """.formatted(code));
            case ACCOUNT_DELETION -> send(to, "Confirmation de suppression de ton compte Joutio", """
                    <h2>Suppression de ton compte Joutio</h2>
                    <p>Voici ton code de confirmation :</p>
                    <p style="font-size:32px;font-weight:bold;letter-spacing:6px">%s</p>
                    <p>Ce code expire dans 10 minutes. Si tu n'as pas demandé cette suppression, ignore cet email : ton compte reste actif.</p>
                    """.formatted(code));
        }
    }

    /** Une suspension déjà levée, ou un compte supprimé depuis, n'appelle plus d'e-mail. */
    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(AccountSuspended event) {
        accounts.suspension(event.account()).ifPresent(suspension -> accounts.find(event.account())
                .ifPresent(account -> send(account.getEmail(), "Ton compte Joutio a été suspendu", suspended(suspension))));
    }

    private void send(Email to, String subject, String content) {
        resend.send(to.email(), subject, content);
    }

    private static String suspended(Suspension suspension) {
        return """
                <h2>Compte suspendu</h2>
                <p>Ton compte Joutio est suspendu %s.</p>
                <p><strong>Motif :</strong> %s</p>
                <p>Si tu penses qu'il s'agit d'une erreur, tu peux répondre à cet email.</p>
                """.formatted(suspension.getUntil() == null ? "définitivement" : "jusqu'au " + DATE.format(suspension.getUntil()), label(suspension.getReason()));
    }

    private static String label(SuspensionReason reason) {
        return switch (reason) {
            case HARASSMENT -> "harcèlement";
            case HATE_SPEECH -> "discours haineux";
            case THREATS -> "menaces ou violence";
            case IMPERSONATION -> "usurpation d'identité";
            case PRIVACY_VIOLATION -> "atteinte à la vie privée";
            case INAPPROPRIATE_CONTENT -> "contenu inapproprié";
            case SPAM -> "spam";
            case COPYRIGHT -> "atteinte au droit d'auteur";
            case CHEATING -> "triche";
            case EXPLOIT_ABUSE -> "exploitation de faille";
            case MULTIPLE_ACCOUNTS -> "comptes multiples ou contournement";
            case TERMS_VIOLATION -> "violation des conditions d'utilisation";
            case MINOR_SAFETY -> "mise en danger de mineurs";
            case FRAUD -> "fraude ou arnaque";
            case OTHER -> "autre";
        };
    }
}
