package com.joutio.media.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** La limite multipart n'existe que sur un vrai serveur : MockMvc ne la connaît pas. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UploadTooLargeTests {

    @LocalServerPort int port;
    @Autowired AccountService accounts;
    @MockitoBean JwtDecoder tokens;

    @Test
    void aFileBeyondTheMultipartLimitIsRefusedWithTheSameCode() throws Exception {
        UUID ada = UUID.randomUUID();
        accounts.register(new AccountIdentifier(ada), new Email(ada + "@joutio.test"), null);
        given(tokens.decode(anyString())).willReturn(Jwt.withTokenValue("t").header("alg", "none").subject(ada.toString()).build());
        byte[] head = "--x\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.png\"\r\n\r\n".getBytes(StandardCharsets.UTF_8);
        byte[] file = new byte[6 * 1024 * 1024 + 1024];
        byte[] tail = "\r\n--x--\r\n".getBytes(StandardCharsets.UTF_8);
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> answer = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/media"))
                    .header("Authorization", "Bearer t")
                    .header("Content-Type", "multipart/form-data; boundary=x")
                    .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(head, file, tail)))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertThat(answer.statusCode()).isEqualTo(413);
            assertThat(answer.body()).contains("urn:joutio:media:tooLarge");
        }
    }
}
