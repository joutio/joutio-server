package com.joutio.media.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.aggregate.MediaAsset;
import com.joutio.media.configuration.MediaProperties;
import com.joutio.media.identifier.MediaAssetIdentifier;
import com.joutio.media.repository.MediaAssets;
import com.joutio.media.spi.ImageUsage;
import java.util.Set;
import java.util.stream.Collectors;
import com.joutio.media.valueobject.MediaOrigin;
import com.joutio.media.valueobject.NormalizedImage;
import com.joutio.media.valueobject.RightsDeclaration;
import com.joutio.media.valueobject.UploadedMedia;
import com.joutio.shared.exception.Problem;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Les images des joueurs : leur envoi et leur suppression. */
@Slf4j
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class MediaService {

    private final MediaAssets assets;
    private final ImageService images;
    private final StorageService storage;
    private final MediaProperties properties;
    private final Clock clock;
    private final List<ImageUsage> usages;

    /**
     * La même image du même joueur rend la ligne existante, et repousse sa purge. L'objet est écrit dans le stockage avant la ligne, hors transaction :
     * un échec entre les deux laisse un objet orphelin, que l'inventaire purge.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public UploadedMedia upload(AccountIdentifier uploader,
                                byte @Nullable [] content,
                                boolean rightsDeclared,
                                @Nullable String termsVersion,
                                @Nullable String sourceNote) {
        if (!rightsDeclared && properties.requireRightsDeclaration()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:media:rightsNotDeclared",
                    "Confirm that you hold the rights to this image, or that it is free of rights (rightsDeclared=true)");
        }
        if (content == null || content.length == 0) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:media:fileMissing", "The multipart part 'file' is required and must not be empty");
        }
        if (content.length > properties.maxFileSize().toBytes()) {
            throw new Problem(HttpStatus.CONTENT_TOO_LARGE, "urn:joutio:media:tooLarge",
                    "A file must not exceed " + properties.maxFileSize().toBytes() + " bytes");
        }
        NormalizedImage image = images.normalize(content);
        Association<Account, AccountIdentifier> owner = Association.forId(uploader);
        var existing = assets.findByUploadedByAndSha256(owner, image.sha256());
        if (existing.isPresent()) {
            return uploaded(assets.save(existing.get().uploadedAgain(clock.instant())));
        }
        admit(assets.findByUploadedBy(owner), image.content().length);
        RightsDeclaration declaration = rightsDeclared ? new RightsDeclaration(clock.instant(), termsVersion, sourceNote) : null;
        MediaAsset asset = new MediaAsset(new MediaAssetIdentifier(UUID.randomUUID()), uploader, image, storage.urlOf(image.objectKey()),
                declaration, clock.instant());
        storage.put(image);
        return uploaded(assets.save(asset));
    }

    /**
     * Refuse une adresse que Joutio n'a pas donnée : un envoi qui a sa ligne, ou une image de départ. Une autre adresse ferait
     * charger à tous les joueurs ce que son auteur veut.
     */
    @Transactional(readOnly = true)
    public void requireIssued(String url) {
        if (!storage.keyOf(url).filter(this::issued).isPresent()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:media:unknownUrl",
                    "Send the image with POST /api/media and use the URL it answers");
        }
    }

    private boolean issued(String key) {
        return MediaOrigin.holdsSeed(key) || !assets.findByObjectKey(key).isEmpty();
    }

    void discard(Collection<MediaAsset> discarded) {
        discarded.forEach(assets::delete);
    }

    /** Efface les lignes de cet objet ; vrai si plus aucune ne le désigne. Un renvoi fait entre-temps garde la sienne. */
    boolean forget(String key, Instant limit) {
        assets.deleteLastUploadedBefore(key, limit);
        return assets.findByObjectKey(key).isEmpty();
    }

    @Transactional(readOnly = true)
    List<MediaAsset> all() {
        return assets.findAll();
    }

    @Transactional(readOnly = true)
    List<MediaAsset> stored(Collection<String> keys) {
        return assets.findByObjectKeyIn(keys);
    }

    /**
     * Ses lignes sont effacées, et les objets que personne d'autre ne désigne ni n'affiche. Un objet gardé parce qu'il est affiché,
     * comme un stockage en panne, laisse un orphelin que l'inventaire purge quand plus rien ne le montre.
     */
    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(AccountDeleted event) {
        List<MediaAsset> owned = assets.findByUploadedBy(Association.forId(event.account()));
        owned.forEach(assets::delete);
        Set<String> shown = shownWithout(owned.stream().map(MediaAsset::getUrl).toList(), event.account());
        owned.stream().filter(asset -> !shown.contains(asset.getUrl())).map(MediaAsset::getObjectKey).distinct()
                .filter(key -> assets.findByObjectKey(key).isEmpty())
                .forEach(this::deleteQuietly);
    }

    private Set<String> shownWithout(List<String> urls, AccountIdentifier leaving) {
        if (urls.isEmpty()) {
            return Set.of();
        }
        return usages.stream().flatMap(usage -> usage.shownWithout(urls, leaving).stream()).collect(Collectors.toSet());
    }

    private void deleteQuietly(String key) {
        try {
            storage.delete(key);
        } catch (Problem unavailable) {
            log.warn("Orphan media object left in the storage: {}", key);
        }
    }

    private void admit(List<MediaAsset> owned, long additionalBytes) {
        long bytes = owned.stream().mapToLong(MediaAsset::getSizeBytes).sum();
        if (owned.size() >= properties.maxAssetsPerUser() || bytes + additionalBytes > properties.maxBytesPerUser().toBytes()) {
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:media:quotaExceeded", "Image quota reached (max "
                    + properties.maxAssetsPerUser() + " images and " + properties.maxBytesPerUser().toBytes() + " bytes)");
        }
    }

    private static UploadedMedia uploaded(MediaAsset asset) {
        return new UploadedMedia(asset.getId(), asset.getUrl(), asset.getContentType(), asset.getSizeBytes(), asset.getWidth(), asset.getHeight());
    }
}
