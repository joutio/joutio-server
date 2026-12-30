package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.player.identifier.PlayerIdentifier;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.UnsupportedEncodingException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Les erreurs que les apps remontent. */
@ExtendWith(OutputCaptureExtension.class)
class ClientErrorTests extends ScreenTestSupport {

    @Autowired MeterRegistry meters;

    @Test
    void anErrorIsAcceptedCountedAndLogged(CapturedOutput output) throws UnsupportedEncodingException {
        String route = "/accepted/" + UUID.randomUUID();

        MvcTestResult result = report(player(), """
                {"type":"JS_ERROR","message":"boom\\nagain","stack":"at x","route":"%s","buildId":"build-1","source":"window.error"}
                """.formatted(route));

        assertThat(result).hasStatus(HttpStatus.ACCEPTED);
        assertThat(result.getResponse().getContentAsString()).isEmpty();
        assertThat(meters.get("joutio.client.errors").tags("type", "JS_ERROR", "route", "/accepted/{id}").counter().count()).isEqualTo(1);
        assertThat(output).contains("client_error type=JS_ERROR route=/accepted/{id} build=build-1 source=window.error message=boom again stack=at x");
        assertThat(meters.get("joutio.client.errors").counters())
                .allSatisfy(counter -> assertThat(counter.getId().getTags()).noneMatch(tag -> tag.getValue().contains("boom")));
    }

    @Test
    void anUnknownTypeIsCountedAsUnknown() {
        assertThat(report(player(), "{\"type\":\"WEIRD\",\"message\":\"boom\",\"route\":\"/unknown-type\"}"))
                .hasStatus(HttpStatus.ACCEPTED);

        assertThat(meters.get("joutio.client.errors").tags("type", "UNKNOWN", "route", "/unknown-type").counter().count()).isEqualTo(1);
    }

    @Test
    void theTwentyFirstErrorIsRefused() {
        PlayerIdentifier me = player();
        String error = "{\"type\":\"API_ERROR\",\"message\":\"boom\"}";
        for (int i = 0; i < 20; i++) {
            assertThat(report(me, error)).hasStatus(HttpStatus.ACCEPTED);
        }

        assertThat(report(me, error)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(report(player(), error)).hasStatus(HttpStatus.ACCEPTED);
    }

    @Test
    void aRouteNeverCarriesAnIdentifier() {
        assertThat(report(player(), """
                {"type":"REACT_RENDER","message":"boom","route":"/carried/123e4567-e89b-12d3-a456-426614174000/games/42"}
                """)).hasStatus(HttpStatus.ACCEPTED);

        assertThat(meters.get("joutio.client.errors").tags("type", "REACT_RENDER", "route", "/carried/{id}/games/{id}").counter().count())
                .isEqualTo(1);
    }

    @Test
    void anErrorWithoutMessageOrTooLongIsRefused() {
        PlayerIdentifier me = player();

        assertThat(report(me, "{\"type\":\"JS_ERROR\",\"message\":\"\"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(report(me, "{\"type\":\"JS_ERROR\",\"message\":\"m\",\"route\":\"" + "a".repeat(121) + "\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult report(PlayerIdentifier me, String body) {
        return mvc.post().uri("/api/telemetry/client-errors").contentType(MediaType.APPLICATION_JSON).content(body)
                .with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }
}
