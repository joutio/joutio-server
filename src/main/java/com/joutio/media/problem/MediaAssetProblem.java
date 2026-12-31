package com.joutio.media.problem;

import com.joutio.shared.problem.Problem;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus d'une image envoyée ou stockée. */
public abstract sealed class MediaAssetProblem extends Problem {

    private MediaAssetProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private MediaAssetProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class RightsNotDeclared extends MediaAssetProblem {

        public RightsNotDeclared() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:media:rightsNotDeclared", "Confirm that you hold the rights to this image, or that it is free of rights (rightsDeclared=true)");
        }
    }

    public static final class FileMissing extends MediaAssetProblem {

        public FileMissing() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:media:fileMissing", "The multipart part 'file' is required and must not be empty");
        }
    }

    public static final class FileTooLarge extends MediaAssetProblem {

        public FileTooLarge() {
            super(HttpStatus.CONTENT_TOO_LARGE, "urn:joutio:media:tooLarge", "The file is too large");
        }
    }

    public static final class UnsupportedImageFormat extends MediaAssetProblem {

        public UnsupportedImageFormat() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:media:unsupportedFormat", "Only JPEG and PNG images are supported");
        }
    }

    public static final class InvalidImage extends MediaAssetProblem {

        public InvalidImage(String detail) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:media:invalidImage", detail);
        }
    }

    public static final class MediaQuotaExceeded extends MediaAssetProblem {

        public MediaQuotaExceeded(long maxImages, long maxBytes) {
            super(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:media:quotaExceeded", "Image quota reached (max " + maxImages + " images and " + maxBytes + " bytes)");
        }
    }

    public static final class UnknownMediaUrl extends MediaAssetProblem {

        public UnknownMediaUrl() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:media:unknownUrl", "Send the image with POST /api/media and use the URL it answers");
        }
    }

    public static final class ObjectKeyMissing extends MediaAssetProblem {

        public ObjectKeyMissing() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:media:invalidAdminRequest", "The object key is required");
        }
    }

    public static final class MediaObjectNotFound extends MediaAssetProblem {

        public MediaObjectNotFound(String key) {
            super(HttpStatus.NOT_FOUND, "urn:joutio:media:objectNotFound", "No stored object or asset matches this key",
                    Map.of("objectKey", key));
        }
    }

    public static final class MediaObjectReferenced extends MediaAssetProblem {

        public MediaObjectReferenced(String key, long references) {
            super(HttpStatus.CONFLICT, "urn:joutio:media:referenced", "The object is still referenced; use force=true to delete it anyway",
                    Map.of("objectKey", key, "references", references));
        }
    }

    public static final class StorageUnavailable extends MediaAssetProblem {

        public StorageUnavailable(String detail) {
            super(HttpStatus.SERVICE_UNAVAILABLE, "urn:joutio:media:storageUnavailable", detail);
        }
    }
}
