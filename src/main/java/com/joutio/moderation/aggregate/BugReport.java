package com.joutio.moderation.aggregate;

import com.joutio.moderation.event.BugReportEvent.BugReportClosed;
import com.joutio.moderation.event.BugReportEvent.BugReported;
import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.moderation.valueobject.BugContext;
import com.joutio.moderation.valueobject.BugDescription;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/**
 * Un bug signalé depuis une app, par un joueur connecté, ou depuis le site, par n'importe qui. Ouvert jusqu'à ce que le staff le
 * dise traité. Un compte supprimé n'y laisse que la description et le contexte technique.
 */
@Getter
public class BugReport extends AbstractAggregateRoot<BugReport> implements AggregateRoot<BugReport, BugReportIdentifier> {

    private final BugReportIdentifier id;
    private final BugDescription description;
    private final BugContext context;
    private @Nullable String screenshotUrl;
    private @Nullable Association<Player, PlayerIdentifier> reporter;
    /** Pour répondre à qui écrit depuis le site ; un joueur a son compte. */
    private final @Nullable String email;
    private final Instant receivedAt;
    private @Nullable Instant closedAt;
    private @Nullable Association<Player, PlayerIdentifier> closedBy;
    private @Version Long version;

    /** Depuis une app. */
    public BugReport(PlayerIdentifier reporter, BugDescription description, BugContext context, @Nullable String screenshotUrl, Instant now) {
        this(description, context, screenshotUrl, reporter, null, now);
    }

    /** Depuis le site. */
    public BugReport(BugDescription description, BugContext context, @Nullable String email, Instant now) {
        this(description, context, null, null, email == null || email.isBlank() ? null : email.strip(), now);
    }

    private BugReport(BugDescription description, BugContext context, @Nullable String screenshotUrl, @Nullable PlayerIdentifier reporter,
                      @Nullable String email, Instant now) {
        this.id = new BugReportIdentifier(UUID.randomUUID());
        this.description = description;
        this.context = context;
        this.screenshotUrl = screenshotUrl;
        this.reporter = reporter == null ? null : Association.forId(reporter);
        this.email = email;
        this.receivedAt = now;
        registerEvent(new BugReported(id, context.platform(), description.description(), now));
    }

    /** Sans effet s'il l'est déjà. */
    public BugReport close(PlayerIdentifier by, Instant now) {
        if (open()) {
            closedAt = now;
            closedBy = Association.forId(by);
            registerEvent(new BugReportClosed(id, now));
        }
        return this;
    }

    /** Le compte de celui qui l'a signalé est supprimé : ni nom, ni capture. */
    public BugReport forgetReporter() {
        reporter = null;
        screenshotUrl = null;
        return this;
    }

    public boolean open() {
        return closedAt == null;
    }

    public static Problem notFound() {
        return new Problem(HttpStatus.NOT_FOUND, "urn:joutio:bug:notFound", "The bug report was not found");
    }
}
