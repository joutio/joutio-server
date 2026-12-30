package com.joutio.moderation.valueobject;

import com.joutio.topic.identifier.TopicIdentifier;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jmolecules.ddd.types.ValueObject;

/** Où se trouve un contenu notifié, tel que le notifiant l'écrit : souvent un lien, parfois une phrase. */
public record ContentAddress(String address) implements ValueObject {

    /** Le lien de partage d'un sujet, ou sa page dans l'app web. */
    private static final Pattern TOPIC = Pattern.compile(
            "(?:https?://)?(?:go\\.joutio\\.com/t|app\\.joutio\\.com/topics)/(\\p{XDigit}{8}(?:-\\p{XDigit}{4}){3}-\\p{XDigit}{12})(?:[/?#].*)?",
            Pattern.CASE_INSENSITIVE);

    /** Le sujet que l'adresse désigne ; il a pu être supprimé depuis. */
    public Optional<TopicIdentifier> topic() {
        Matcher link = TOPIC.matcher(address.strip());
        return link.matches() ? Optional.of(new TopicIdentifier(UUID.fromString(link.group(1)))) : Optional.empty();
    }
}
