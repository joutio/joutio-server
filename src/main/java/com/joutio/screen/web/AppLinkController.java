package com.joutio.screen.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.joutio.screen.configuration.ShareProperties;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Les déclarations Universal Links et App Links : l'app installée ouvre les liens sans passer par la page. */
@RestController
@RequiredArgsConstructor
class AppLinkController {

    private static final CacheControl ONE_HOUR = CacheControl.maxAge(Duration.ofHours(1));

    private final ShareProperties share;

    @GetMapping(value = "/.well-known/apple-app-site-association", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AppleAppSiteAssociation> appleAppSiteAssociation() {
        List<AppLinkComponent> paths = List.of(new AppLinkComponent("/p/*"), new AppLinkComponent("/t/*"), new AppLinkComponent("/j/*"));
        AppLinkDetails details = new AppLinkDetails(filled(share.appleAppIds()), paths);
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .body(new AppleAppSiteAssociation(new AppLinks(List.of(details))));
    }

    @GetMapping(value = "/.well-known/assetlinks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<List<AssetLink>> assetLinks() {
        AssetLinkTarget target = new AssetLinkTarget("android_app", share.androidPackage(), filled(share.androidSha256()));
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .body(List.of(new AssetLink(List.of("delegate_permission/common.handle_all_urls"), target)));
    }

    private static List<String> filled(List<String> values) {
        return values.stream().filter(value -> !value.isBlank()).toList();
    }

    record AppleAppSiteAssociation(AppLinks applinks) {}

    record AppLinks(List<AppLinkDetails> details) {}

    record AppLinkDetails(@JsonProperty("appIDs") List<String> appIds, List<AppLinkComponent> components) {}

    record AppLinkComponent(@JsonProperty("/") String path) {}

    record AssetLink(List<String> relation, AssetLinkTarget target) {}

    record AssetLinkTarget(String namespace,
                           @JsonProperty("package_name") String packageName,
                           @JsonProperty("sha256_cert_fingerprints") List<String> sha256CertFingerprints) {}
}
