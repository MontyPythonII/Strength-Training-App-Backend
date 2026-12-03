package com.workout.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.TestcontainersConfiguration;

/**
 * Integration tests for the auth endpoints: emails being matched regardless of capitalization at sign-up and login, and signed-in users changing their password.
 */
@SpringBootTest(properties = "app.jwt.secret=test-secret-that-is-at-least-32-bytes-long")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthControllerTests
{
    private static final String PASSWORD = "password123";
    private static final String NEW_PASSWORD = "new-password-456";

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

    @Test
    void changePasswordSwapsWhichPasswordLogsIn() throws Exception
    {
        String email = this.uniqueEmail();
        String token = this.registerAndLogin(email);

        this.changePassword(token, PASSWORD, NEW_PASSWORD)
            .andExpect(status().isNoContent());

        this.login(email, PASSWORD)
            .andExpect(status().isUnauthorized());

        this.login(email, NEW_PASSWORD)
            .andExpect(status().isOk());
    }

    // 400 rather than 401, so a client doesn't mistake a typo for an expired session and log the user out
    @Test
    void changePasswordRejectsAWrongCurrentPassword() throws Exception
    {
        String email = this.uniqueEmail();
        String token = this.registerAndLogin(email);

        this.changePassword(token, "not-my-password", NEW_PASSWORD)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("Current password is incorrect"));

        this.login(email, PASSWORD)
            .andExpect(status().isOk());
    }

    @Test
    void changePasswordAppliesTheSignUpLengthRules() throws Exception
    {
        String token = this.registerAndLogin(this.uniqueEmail());

        this.changePassword(token, PASSWORD, "short")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.newPassword").exists());
    }

    @Test
    void changePasswordReturnsUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(put("/api/auth/me/password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(this.changePasswordJson(PASSWORD, NEW_PASSWORD)))
            .andExpect(status().isUnauthorized());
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
        return this.login(email, PASSWORD);
    }

    private ResultActions login(String email, String password) throws Exception
    {
        String body = """
            {"email": "%s", "password": "%s"}
            """.formatted(email, password);

        return this.mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private String registerAndLogin(String email) throws Exception
    {
        this.registerCoach(email).andExpect(status().isCreated());

        String response = this.login(email)
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return JsonPath.read(response, "$.accessToken");
    }

    private ResultActions changePassword(String token, String currentPassword, String newPassword) throws Exception
    {
        return this.mockMvc.perform(put("/api/auth/me/password")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(this.changePasswordJson(currentPassword, newPassword)));
    }

    private String changePasswordJson(String currentPassword, String newPassword)
    {
        return """
            {"currentPassword": "%s", "newPassword": "%s"}
            """.formatted(currentPassword, newPassword);
    }

    private String uniqueEmail()
    {
        return "case-" + UUID.randomUUID() + "@test.com";
    }
}
