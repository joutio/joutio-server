package com.joutio.media.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * @param publicBaseUrl           l'adresse publique des objets : l'adresse d'une image est celle-ci suivie de sa clé
 * @param maxFileSize             la taille maximale du fichier envoyé
 * @param maxDimension            le plus grand côté d'une image stockée
 * @param maxInputDimension       le plus grand côté accepté à l'envoi
 * @param maxPixels               le nombre de pixels accepté à l'envoi
 * @param maxConcurrentDecodes    le nombre d'images décodées en même temps
 * @param jpegQuality             la qualité du JPEG écrit, de 0 à 1
 * @param maxAssetsPerUser        le nombre d'images par joueur
 * @param maxBytesPerUser         les octets stockés par joueur
 * @param requireRightsDeclaration la déclaration de droits est exigée
 */
@ConfigurationProperties("joutio.media")
public record MediaProperties(
        @DefaultValue("") String publicBaseUrl,
        @DefaultValue S3 s3,
        @DefaultValue("5MB") DataSize maxFileSize,
        @DefaultValue("1600") int maxDimension,
        @DefaultValue("8000") int maxInputDimension,
        @DefaultValue("40000000") long maxPixels,
        @DefaultValue("2") int maxConcurrentDecodes,
        @DefaultValue("0.85") float jpegQuality,
        @DefaultValue("200") long maxAssetsPerUser,
        @DefaultValue("100MB") DataSize maxBytesPerUser,
        @DefaultValue("true") boolean requireRightsDeclaration) {

    /** @param pathStyle l'adressage par chemin, obligatoire avec MinIO */
    public record S3(@DefaultValue("") String endpoint,
                     @DefaultValue("us-east-1") String region,
                     @DefaultValue("") String bucket,
                     @DefaultValue("") String accessKey,
                     @DefaultValue("") String secretKey,
                     @DefaultValue("true") boolean pathStyle) {}
}
