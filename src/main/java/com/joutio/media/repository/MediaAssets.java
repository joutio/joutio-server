package com.joutio.media.repository;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.aggregate.MediaAsset;
import com.joutio.media.identifier.MediaAssetIdentifier;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.jmolecules.ddd.integration.AssociationResolver;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MediaAssets extends Repository<MediaAsset, MediaAssetIdentifier>, AssociationResolver<MediaAsset, MediaAssetIdentifier> {

    MediaAsset save(MediaAsset asset);

    void delete(MediaAsset asset);

    Optional<MediaAsset> findByUploadedByAndSha256(Association<Account, AccountIdentifier> uploadedBy, String sha256);

    List<MediaAsset> findByUploadedBy(Association<Account, AccountIdentifier> uploadedBy);

    List<MediaAsset> findByObjectKey(String objectKey);

    List<MediaAsset> findByObjectKeyIn(Collection<String> objectKeys);

    List<MediaAsset> findAll();

    @Modifying
    @Query("delete from MediaAsset a where a.objectKey = :objectKey and a.lastUploadedAt < :limit")
    int deleteLastUploadedBefore(String objectKey, Instant limit);
}
