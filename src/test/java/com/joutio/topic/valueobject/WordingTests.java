package com.joutio.topic.valueobject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.shared.exception.Problem;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class WordingTests {

    static void refused(String type, ThrowingCallable change) {
        assertThatThrownBy(change).isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:question:" + type));
    }

    @Test
    void aWordingNeedsItsTextAndFourAnswers() {
        assertThat(new Wording(" Capitale ? ", " Paris ", "Lyon", "Lille", "Nice", null)).satisfies(it -> {
            assertThat(it.text()).isEqualTo("Capitale ?");
            assertThat(it.a()).isEqualTo("Paris");
        });
        refused("textEmpty", () -> new Wording(" ", "a", "b", "c", "d", null));
        refused("textTooLong", () -> new Wording("x".repeat(256), "a", "b", "c", "d", null));
        refused("answersInvalid", () -> new Wording("?", "a", "b", "c", " ", null));
        refused("imageAltEmpty", () -> new Wording("?", "a", "b", "c", "d", " "));
        refused("imageAltTooLong", () -> new Wording("?", "a", "b", "c", "d", "x".repeat(126)));
    }
}
