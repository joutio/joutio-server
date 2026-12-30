package com.joutio.shared.service;

import com.joutio.shared.configuration.MailProperties;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/** L'envoi d'un e-mail par Resend. Sans clé d'API, il est écrit dans le journal. Les textes sont à qui envoie. */
@Slf4j
@Service
public class ResendService {

    private final MailProperties settings;
    private final RestClient resend;

    ResendService(MailProperties settings, RestClient.Builder http) {
        this.settings = settings;
        this.resend = http.baseUrl(settings.baseUrl()).build();
    }

    /** @param content du HTML : tout ce qui vient d'un utilisateur y est déjà échappé */
    public void send(String to, String subject, String content) {
        if (!StringUtils.hasText(settings.apiKey())) {
            log.warn("No mail API key, not sent to {}: {}\n{}", to, subject, content);
            return;
        }
        String html = "<div style=\"font-family:Arial,sans-serif;max-width:480px;margin:0 auto\">" + content + "</div>";
        resend.post().uri("/emails").header(HttpHeaders.AUTHORIZATION, "Bearer " + settings.apiKey())
                .body(Map.of("from", settings.from(), "to", List.of(to), "subject", subject, "html", html))
                .retrieve().toBodilessEntity();
    }
}
