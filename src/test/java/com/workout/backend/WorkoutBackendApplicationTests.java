package com.workout.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Smoke test that the full application context starts against a real Postgres container.
 */
@SpringBootTest(properties = "app.jwt.secret=test-secret-that-is-at-least-32-bytes-long")
@Import(TestcontainersConfiguration.class)
class WorkoutBackendApplicationTests
{
    @Test
    void contextLoads()
    {}
}