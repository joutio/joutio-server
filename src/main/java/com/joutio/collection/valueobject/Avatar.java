package com.joutio.collection.valueobject;

import com.joutio.collection.problem.LoadoutProblem.InvalidAvatarTraits;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jmolecules.ddd.types.ValueObject;

/**
 * Un avatar : un style et ses traits. Le catalogue des variantes est celui des clients : seule la forme des traits est
 * vérifiée, et ceux qui se débloquent sont connus d'{@link AvatarTrait}.
 */
public record Avatar(AvatarStyle style, Map<String, String> traits) implements ValueObject {

    private static final int MAX_TRAITS = 32;
    private static final Pattern NAME = Pattern.compile("^[a-z][A-Za-z0-9]{0,31}$");
    private static final Pattern VALUE = Pattern.compile("^#?[A-Za-z0-9_]{1,32}$");

    public Avatar {
        if (traits.size() > MAX_TRAITS) {
            throw new InvalidAvatarTraits("At most " + MAX_TRAITS + " avatar traits");
        }
        traits.forEach((name, value) -> {
            if (!NAME.matcher(name).matches()) {
                throw new InvalidAvatarTraits("Invalid avatar trait name: " + name);
            }
            if (value == null || !VALUE.matcher(value).matches()) {
                throw new InvalidAvatarTraits("Invalid value for avatar trait " + name);
            }
        });
        traits = Map.copyOf(traits);
    }

    /** Ce qu'il faut pouvoir utiliser pour le porter : son style, puis ses traits qui se débloquent. */
    public List<Cosmetic> cosmetics() {
        return Stream.concat(
                Stream.of(style.getCosmetic()),
                Arrays.stream(AvatarTrait.values()).filter(it -> it.wornBy(this)).map(AvatarTrait::getCosmetic)).toList();
    }
}
