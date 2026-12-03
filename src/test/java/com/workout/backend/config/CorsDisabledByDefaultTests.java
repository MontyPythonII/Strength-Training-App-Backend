package com.workout.backend.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.workout.backend.support.ApiIntegrationTest;

/**
 * With no origins configured, which is the default, no other site's frontend can call the API from a browser.
 */
class CorsDisabledByDefaultTests extends ApiIntegrationTest
{
    @Test
    void preflightIsRejectedWhenNoOriginsAreConfigured() throws Exception
    {
        this.mockMvc.perform(options("/api/coach/exercises")
                .header(HttpHeaders.ORIGIN, "https://app.example.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
