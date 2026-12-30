package com.joutio.screen.web;

import com.joutio.screen.configuration.ShareProperties;
import com.joutio.screen.service.SharePageService;
import com.joutio.screen.view.SharePage;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Les liens {@code go.joutio.com}, publics : un aperçu pour les messageries, puis une redirection selon l'appareil. */
@RestController
class ShareLinkController {

    /** Les identifiants acceptés : aucune balise ni guillemet ne peut atteindre la page. */
    private static final Pattern ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");
    private static final MediaType HTML = new MediaType("text", "html", StandardCharsets.UTF_8);
    private static final CacheControl PUBLIC_FIVE_MINUTES = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final SharePageService pages;
    private final SharePageRenderer renderer;

    ShareLinkController(SharePageService pages, ShareProperties properties) {
        this.pages = pages;
        this.renderer = new SharePageRenderer(properties);
    }

    @GetMapping("/go/p/{playerId}")
    ResponseEntity<String> profile(@PathVariable String playerId) {
        return render("p", playerId, pages::profile, PUBLIC_FIVE_MINUTES);
    }

    @GetMapping("/go/t/{topicId}")
    ResponseEntity<String> topic(@PathVariable String topicId) {
        return render("t", topicId, pages::topic, PUBLIC_FIVE_MINUTES);
    }

    /** Le statut d'un salon change : un lien expiré doit le dire tout de suite. */
    @GetMapping("/go/j/{roomId}")
    ResponseEntity<String> room(@PathVariable String roomId) {
        return render("j", roomId, pages::room, CacheControl.noCache());
    }

    private ResponseEntity<String> render(String prefix, String id, Function<String, SharePage> page, CacheControl cache) {
        if (!ID.matcher(id).matches()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(HTML)
                .cacheControl(cache)
                .body(renderer.render(page.apply(id), "/" + prefix + "/" + id));
    }
}
