package com.joutio.media.service;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import com.joutio.media.configuration.MediaProperties;
import com.joutio.media.valueobject.NormalizedImage;
import com.joutio.media.valueobject.StoredObject;
import com.joutio.media.valueobject.StoredPage;
import com.joutio.shared.exception.Problem;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/** Le stockage des images, S3 ou MinIO. Une panne est un refus {@code storageUnavailable}. */
@Slf4j
@Service
class StorageService {

    private final S3Client s3;
    private final String bucket;
    private final String publicBaseUrl;

    StorageService(S3Client s3, MediaProperties properties) {
        this.s3 = s3;
        this.bucket = properties.s3().bucket();
        this.publicBaseUrl = properties.publicBaseUrl();
    }

    /** L'adresse publique d'un objet. */
    String urlOf(String key) {
        if (publicBaseUrl.isBlank()) {
            throw unavailable("The public media URL is not configured");
        }
        return publicBaseUrl.endsWith("/") ? publicBaseUrl + key : publicBaseUrl + "/" + key;
    }

    /** La clé d'une adresse publique ; vide pour une adresse qui n'est pas la nôtre ou qui en sort. */
    Optional<String> keyOf(String url) {
        if (publicBaseUrl.isBlank() || !url.startsWith(urlOf(""))) {
            return Optional.empty();
        }
        String key = url.substring(urlOf("").length());
        boolean escapes = Arrays.asList(key.split("/")).contains("..") || key.toLowerCase(Locale.ROOT).contains("%2e%2e");
        return escapes ? Optional.empty() : Optional.of(key);
    }

    /** Le contenu d'une clé ne change jamais : elle est gardée un an par les caches. */
    void put(NormalizedImage image) {
        call(() -> s3.putObject(put -> put.bucket(bucket)
                        .key(image.objectKey())
                        .contentType(image.contentType())
                        .cacheControl("public, max-age=31536000, immutable")
                        .metadata(Map.of("sha256", image.sha256())),
                RequestBody.fromBytes(image.content())));
    }

    void delete(String key) {
        call(() -> s3.deleteObject(delete -> delete.bucket(bucket).key(key)));
    }

    boolean exists(String key) {
        return call(() -> {
            try {
                s3.headObject(head -> head.bucket(bucket).key(key));
                return true;
            } catch (NoSuchKeyException absent) {
                return false;
            }
        });
    }

    StoredPage list(@Nullable String prefix, @Nullable String cursor, int size) {
        ListObjectsV2Response page = call(() -> s3.listObjectsV2(list -> list.bucket(bucket)
                .prefix(prefix)
                .continuationToken(cursor)
                .maxKeys(size)));
        List<StoredObject> objects = page.contents().stream()
                .map(object -> new StoredObject(object.key(), object.size(), object.lastModified()))
                .toList();
        return new StoredPage(objects, page.nextContinuationToken());
    }

    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RuntimeException failure) {
            log.error("Media storage failure on bucket {}", bucket, failure);
            throw unavailable("Media storage unavailable");
        }
    }

    private static Problem unavailable(String detail) {
        return new Problem(HttpStatus.SERVICE_UNAVAILABLE, "urn:joutio:media:storageUnavailable", detail);
    }
}
