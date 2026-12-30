package com.joutio.moderation.valueobject;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.topic.identifier.TopicIdentifier;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContentAddressTests {

    static final String TOPIC = "6f1c2f0e-8a0b-4c55-9d7e-0a1b2c3d4e5f";

    @ParameterizedTest
    @ValueSource(strings = {"https://go.joutio.com/t/" + TOPIC, " HTTPS://GO.JOUTIO.COM/t/" + TOPIC + "?utm=x ", "go.joutio.com/t/" + TOPIC + "/",
            "https://app.joutio.com/topics/" + TOPIC + "#classement"})
    void aLinkToATopicNamesIt(String address) {
        assertThat(new ContentAddress(address).topic()).contains(new TopicIdentifier(UUID.fromString(TOPIC)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Harry Potter, question 12", "https://go.joutio.com/p/" + TOPIC, "https://go.joutio.com/t/harry-potter",
            "https://exemple.com/?u=https://go.joutio.com/t/" + TOPIC, "https://go.joutio.com.exemple.com/t/" + TOPIC})
    void anyOtherAddressNamesNone(String address) {
        assertThat(new ContentAddress(address).topic()).isEmpty();
    }
}
