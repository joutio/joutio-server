package com.joutio;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Un seul PostgreSQL et un seul RabbitMQ pour toute la suite, et une base neuve par contexte de test. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    // Les contextes restent en cache avec leur pool de connexions : bien plus que les 100 connexions par défaut.
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine")
            .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=500");

    private static final GenericContainer<?> RABBITMQ = new GenericContainer<>("rabbitmq:4.4.2-alpine")
            .withCopyToContainer(Transferable.of("[rabbitmq_stomp]."), "/etc/rabbitmq/enabled_plugins")
            .withExposedPorts(61613)
            .waitingFor(Wait.forLogMessage(".*Server startup complete.*", 1));

    @Bean
    DynamicPropertyRegistrar broker() {
        RABBITMQ.start();
        return registry -> {
            registry.add("joutio.presence.broker.host", RABBITMQ::getHost);
            registry.add("joutio.presence.broker.port", () -> RABBITMQ.getMappedPort(61613));
        };
    }

    @Bean
    JdbcConnectionDetails database() throws SQLException {
        POSTGRES.start();
        String name = "test_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                var statement = connection.createStatement()) {
            statement.execute("create database " + name);
        }
        String url = "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + name;
        return new JdbcConnectionDetails() {
            @Override
            public String getUsername() {
                return POSTGRES.getUsername();
            }

            @Override
            public String getPassword() {
                return POSTGRES.getPassword();
            }

            @Override
            public String getJdbcUrl() {
                return url;
            }
        };
    }
}
