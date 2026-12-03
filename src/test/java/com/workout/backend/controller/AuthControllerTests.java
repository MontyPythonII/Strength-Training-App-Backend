package com.workout.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.workout.backend.TestcontainersConfiguration;

/**
 * Integration tests for the auth endpoints, focused on emails being matched regardless of capitalization at sign-up and login.
 */
@SpringBootTest(properties = "app.jwt.secret=test-secret-that-is-at-least-32-bytes-long")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthControllerTests
{
    private static final String PASSWORD = "password123";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void registerStoresEmailInLowerCase() throws Exception
    {
        String email = this.uniqueEmail();

        this.registerCoach(email.toUpperCase(Locale.ROOT))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void loginIgnoresEmailCapitalization() throws Exception
    {
        String email = this.uniqueEmail();
        this.registerCoach(email).andExpect(status().isCreated());

        this.login(email.toUpperCase(Locale.ROOT))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").exists());
    }

    @Test
    void registerRejectsSameEmailWithDifferentCapitalization() throws Exception
    {
        String email = this.uniqueEmail();
        this.registerCoach(email).andExpect(status().isCreated());

        this.registerCoach(email.toUpperCase(Locale.ROOT))
            .andExpect(status().isConflict());
    }

    private ResultActions registerCoach(String email) throws Exception
    {
        String body = """
            {"email": "%s", "displayName": "Test Coach", "password": "%s"}
            """.formatted(email, PASSWORD);

        return this.mockMvc.perform(post("/api/auth/coach/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private ResultActions login(String email) throws Exception
    {
        String body = """
            {"email": "%s", "password": "%s"}
            """.formatted(email, PASSWORD);

        return this.mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private String uniqueEmail()
    {
        return "case-" + UUID.randomUUID() + "@test.com";
    }
}
