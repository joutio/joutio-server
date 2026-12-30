package com.joutio.media.aggregate;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.identifier.MediaAssetIdentifier;
import com.joutio.media.valueobject.NormalizedImage;
import com.joutio.media.valueobject.RightsDeclaration;
import java.time.Instant;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Une image envoyée par un joueur, rangée sous la clé de son empreinte. Elle ne change pas : elle est envoyée, parfois renvoyée, puis supprimée. */
@Getter
public class MediaAsset extends AbstractAggregateRoot<MediaAsset> implements AggregateRoot<MediaAsset, MediaAssetIdentifier> {

    private final MediaAssetIdentifier id;
    private final Association<Account, AccountIdentifier> uploadedBy;
    private final String objectKey;
    private final String url;
    private final String contentType;
    private final long sizeBytes;
    private final int width;
    private final int height;
    private final String sha256;
    private final Instant createdAt;
    /** La purge des images non utilisées part de là. */
    private Instant lastUploadedAt;
    private final @Nullable RightsDeclaration rightsDeclaration;

    public MediaAsset(MediaAssetIdentifier id, AccountIdentifier uploadedBy, NormalizedImage image, String url,
                      @Nullable RightsDeclaration rightsDeclaration, Instant now) {
        this.id = id;
        this.uploadedBy = Association.forId(uploadedBy);
        this.objectKey = image.objectKey();
        this.url = url;
        this.contentType = image.contentType();
        this.sizeBytes = image.content().length;
        this.width = image.width();
        this.height = image.height();
        this.sha256 = image.sha256();
        this.createdAt = now;
        this.lastUploadedAt = now;
        this.rightsDeclaration = rightsDeclaration;
    }

    /** Le même joueur renvoie la même image : il va sans doute s'en servir. */
    public MediaAsset uploadedAgain(Instant now) {
        this.lastUploadedAt = now;
        return this;
    }
}
