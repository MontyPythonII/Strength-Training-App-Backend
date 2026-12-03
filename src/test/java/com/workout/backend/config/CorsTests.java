package com.workout.backend.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.workout.backend.TestcontainersConfiguration;

/**
 * Integration tests for CORS with one allowed origin configured. Needs its own application context because the allowed origins are fixed at startup. CorsDisabledByDefaultTests covers the default of no origins.
 */
@SpringBootTest(properties = {
    "app.jwt.secret=test-secret-that-is-at-least-32-bytes-long",
    "app.cors.allowed-origins=https://app.example.com, https://admin.example.com"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CorsTests
{
    private static final String ALLOWED_ORIGIN = "https://app.example.com";

    @Autowired
    private MockMvc mockMvc;

    // No token on a preflight, so this also proves preflights are answered before authentication
    @Test
    void preflightFromAnAllowedOriginIsAccepted() throws Exception
    {
        this.preflight(ALLOWED_ORIGIN, "/api/coach/exercises", "POST", "Authorization, Content-Type")
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN))
            .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void everyListedOriginIsAllowed() throws Exception
    {
        this.preflight("https://admin.example.com", "/api/coach/exercises", "GET", "Authorization")
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://admin.example.com"));
    }

    @Test
    void preflightAllowsTheTimeZoneHeaderUsedWhenLogging() throws Exception
    {
        this.preflight(ALLOWED_ORIGIN, "/api/athlete/routines/complete", "POST", "Authorization, Content-Type, X-Time-Zone")
            .andExpect(status().isOk());
    }

    @Test
    void preflightFromAnotherOriginIsRejected() throws Exception
    {
        this.preflight("https://evil.example.com", "/api/coach/exercises", "POST", "Authorization")
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    // Error responses need the header too, or the browser hides the error from the frontend
    @Test
    void rejectedRequestsStillCarryTheCorsHeader() throws Exception
    {
        this.mockMvc.perform(post("/api/auth/login")
                .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"nobody@test.com\", \"password\": \"wrong-password\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN));
    }

    private ResultActions preflight(String origin, String url, String method, String requestHeaders) throws Exception
    {
        return this.mockMvc.perform(options(url)
            .header(HttpHeaders.ORIGIN, origin)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, requestHeaders));
    }
}
