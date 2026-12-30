package com.joutio.player.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import java.nio.charset.StandardCharsets;
import java.util.SplittableRandom;
import java.util.UUID;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** 3 à 20 lettres, chiffres ou tirets bas, une lettre d'abord. Unique sans tenir compte des majuscules. */
public record Pseudonym(String pseudonym) implements ValueObject {

    private static final String FORM = "[A-Za-z][A-Za-z0-9_]{2,19}";
    private static final String[] ADJECTIVES = {
            "Swift", "Brave", "Calm", "Bold", "Bright", "Cool", "Dark", "Epic", "Fast", "Fierce",
            "Glad", "Grand", "Happy", "Iron", "Jolly", "Kind", "Lucky", "Mega", "Noble", "Proud",
            "Quick", "Rare", "Sharp", "Sly", "Smart", "Soft", "Stern", "Super", "True", "Wild"};
    private static final String[] ANIMALS = {
            "Bear", "Cat", "Crow", "Deer", "Eagle", "Falcon", "Fox", "Hawk", "Jaguar", "Lion",
            "Lynx", "Otter", "Owl", "Panda", "Panther", "Raven", "Shark", "Tiger", "Wolf", "Zebra"};

    public Pseudonym {
        if (!valid(pseudonym)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:pseudonymInvalid",
                    "The pseudonym must be 3 to 20 characters: letters, digits or underscore, starting with a letter");
        }
    }

    public static boolean valid(String candidate) {
        return candidate.matches(FORM);
    }

    /** {@code SwiftFox42} : toujours le même pour un joueur et un essai donnés, si bien qu'une inscription rejouée retombe dessus. */
    public static Pseudonym proposedFor(PlayerIdentifier player, int attempt) {
        byte[] seed = (player.id() + ":" + attempt).getBytes(StandardCharsets.UTF_8);
        SplittableRandom random = new SplittableRandom(UUID.nameUUIDFromBytes(seed).getMostSignificantBits());
        return new Pseudonym(ADJECTIVES[random.nextInt(ADJECTIVES.length)] + ANIMALS[random.nextInt(ANIMALS.length)] + random.nextInt(10, 100));
    }
}
