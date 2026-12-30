package com.joutio.topic.valueobject;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** La forme d'un texte qu'on compare : sans accents, sans casse, sans espaces autour. */
public final class SearchText {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");

    private SearchText() {}

    /** Les mots d'une saisie, comparables : coupée sur tout ce qui n'est ni lettre ni chiffre, sans doublon. */
    public static Stream<String> words(String text) {
        return SEPARATORS.splitAsStream(of(text)).filter(it -> !it.isEmpty()).distinct();
    }

    public static String of(String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        return MARKS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT).strip();
    }
}
