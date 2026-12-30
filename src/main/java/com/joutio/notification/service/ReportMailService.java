package com.joutio.notification.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.moderation.event.BugReportEvent.BugReported;
import com.joutio.moderation.event.ContentNoticeReceived;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReported;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReported;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.service.ResendService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.util.HtmlUtils;

/**
 * L'e-mail d'un signalement à arbitrer, en plus de la notification. Une question ou un joueur n'en envoie qu'un tant qu'il
 * a un signalement ouvert : celui du premier. Chaque contenu illicite et chaque bug envoie le sien.
 */
@Service
@RequiredArgsConstructor
class ReportMailService {

    private final NotificationService notifications;
    private final NotificationPreferencesService preferences;
    private final AccountService accounts;
    private final PlayerService players;
    private final ResendService mails;

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(QuestionReported event) {
        if (event.open() != 1) {
            return;
        }
        String topic = notifications.topicName(event.topic());
        // Qui a coupé la catégorie « Questions » ne reçoit ni notification ni e-mail.
        send(notifications.arbiters(event.topic()).stream().filter(it -> preferences.enabled(it, NotificationCategory.QUESTION)).toList(),
                "Une question a été signalée", """
                        <h2>Question signalée</h2>
                        <p>Une question du sujet <strong>%s</strong> a été signalée. Ouvre l'atelier du sujet pour l'arbitrer.</p>
                        """.formatted(HtmlUtils.htmlEscape(topic)));
    }

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(PlayerReported event) {
        if (event.open() != 1) {
            return;
        }
        String pseudonym = players.find(event.player()).map(it -> it.getPseudonym().pseudonym()).orElse("");
        send(notifications.staff(), "Un joueur a été signalé", """
                <h2>Joueur signalé</h2>
                <p>Le joueur <strong>%s</strong> a été signalé. Ouvre Modération dans Joutio pour l'arbitrer.</p>
                """.formatted(HtmlUtils.htmlEscape(pseudonym)));
    }

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(ContentNoticeReceived event) {
        send(notifications.staff(), "Un contenu a été signalé comme illicite", """
                <h2>Contenu signalé</h2>
                <p><strong>Motif :</strong> %s</p>
                <p><strong>Adresse :</strong> %s</p>
                <p>Ouvre Modération dans Joutio pour rendre ta décision.</p>
                """.formatted(switch (event.category()) {
            case COPYRIGHT -> "droit d'auteur";
            case IMAGE_RIGHTS -> "droit à l'image";
            case IMPERSONATION -> "usurpation d'identité";
            case OTHER_ILLEGAL -> "autre contenu illicite";
        }, HtmlUtils.htmlEscape(event.contentUrl())));
    }

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(BugReported event) {
        send(notifications.staff(), "Un bug a été signalé", """
                <h2>Bug signalé</h2>
                <p><strong>Depuis :</strong> %s</p>
                <p>%s</p>
                <p>Ouvre Modération dans Joutio pour lire le détail.</p>
                """.formatted(switch (event.platform()) {
            case WEB -> "l'app web";
            case IOS -> "l'app iOS";
            case ANDROID -> "l'app Android";
            case SITE -> "le site";
        }, HtmlUtils.htmlEscape(event.description())));
    }

    private void send(List<PlayerIdentifier> recipients, String subject, String content) {
        accounts.byId(recipients.stream().map(player -> new AccountIdentifier(player.id())).toList()).values()
                .forEach(account -> mails.send(account.getEmail().email(), subject, content));
    }
}
