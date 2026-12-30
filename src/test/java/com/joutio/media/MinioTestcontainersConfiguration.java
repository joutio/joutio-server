package com.joutio.media;

import java.time.Duration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import software.amazon.awssdk.services.s3.S3Client;

/** Le stockage des tests : la même image MinIO que docker-compose.yml, avec son bucket. */
@TestConfiguration(proxyBeanMethods = false)
public class MinioTestcontainersConfiguration {

    public static final String BUCKET = "joutio-media";
    public static final String BASE_URL = "http://media.joutio.test/joutio-media/";

    // Un seul MinIO pour toute la suite ; chaque test vide le bucket avant de s'en servir.
    private static final GenericContainer<?> MINIO = new GenericContainer<>("docker.io/bitnamilegacy/minio:2025.7.23-debian-12-r5")
            .withCreateContainerCmdModifier(command -> command.withUser("root").withEntrypoint("/opt/bitnami/minio/bin/minio"))
                .withCommand("server", "/data")
                .withEnv("MINIO_ROOT_USER", "joutio")
                .withEnv("MINIO_ROOT_PASSWORD", "joutio-minio")
                .withExposedPorts(9000)
                .waitingFor(Wait.forHttp("/minio/health/live").forPort(9000).withStartupTimeout(Duration.ofMinutes(2)));

    @Bean
    DynamicPropertyRegistrar mediaProperties() {
        MINIO.start();
        return registry -> {
            registry.add("joutio.media.public-base-url", () -> BASE_URL);
            registry.add("joutio.media.s3.endpoint", () -> "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000));
            registry.add("joutio.media.s3.bucket", () -> BUCKET);
            registry.add("joutio.media.s3.access-key", () -> "joutio");
            registry.add("joutio.media.s3.secret-key", () -> "joutio-minio");
        };
    }

    /** Vide le bucket, en le créant au besoin. */
    public static void emptyBucket(S3Client s3) {
        if (s3.listBuckets().buckets().stream().noneMatch(bucket -> bucket.name().equals(BUCKET))) {
            s3.createBucket(create -> create.bucket(BUCKET));
        }
        s3.listObjectsV2Paginator(list -> list.bucket(BUCKET)).contents()
                .forEach(object -> s3.deleteObject(delete -> delete.bucket(BUCKET).key(object.key())));
    }

    public static boolean holds(S3Client s3, String key) {
        return s3.listObjectsV2(list -> list.bucket(BUCKET).prefix(key)).contents().stream().anyMatch(object -> object.key().equals(key));
    }
}
