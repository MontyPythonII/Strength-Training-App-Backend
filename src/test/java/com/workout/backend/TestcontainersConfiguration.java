package com.workout.backend;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Starts a throwaway Postgres container for integration tests and points the datasource at it.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration
{
    // Matches the version used in production so Flyway migrations run against the same engine
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer()
    {
        return new PostgreSQLContainer("postgres:18");
    }
}
