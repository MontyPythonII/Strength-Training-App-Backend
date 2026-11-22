package com.workout.backend.controller.coach;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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
 * Integration tests for exercise name uniqueness: a coach can't have two exercises with the same name (ignoring case), but different coaches can.
 */
@SpringBootTest(properties = "app.jwt.secret=test-secret-that-is-at-least-32-bytes-long")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CoachExerciseControllerTests
{
    private static final String PASSWORD = "password123";

    @Autowired
    private MockMvc mockMvc;

    private String coachToken;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coachToken = this.registerAndLoginCoach();
    }

    @Test
    void createRejectsDuplicateName() throws Exception
    {
        this.createExercise(this.coachToken, "Back Squat").andExpect(status().isCreated());

        this.createExercise(this.coachToken, "Back Squat")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value("You already have an exercise named: Back Squat"));
    }

    @Test
    void createRejectsDuplicateNameWithDifferentCase() throws Exception
    {
        this.createExercise(this.coachToken, "Back Squat").andExpect(status().isCreated());

        this.createExercise(this.coachToken, "back squat").andExpect(status().isConflict());
    }

    @Test
    void createAllowsSameNameForDifferentCoaches() throws Exception
    {
        String otherCoachToken = this.registerAndLoginCoach();

        this.createExercise(this.coachToken, "Back Squat").andExpect(status().isCreated());
        this.createExercise(otherCoachToken, "Back Squat").andExpect(status().isCreated());
    }

    @Test
    void updateRejectsRenamingToAnotherExercisesName() throws Exception
    {
        this.createExercise(this.coachToken, "Back Squat").andExpect(status().isCreated());
        long deadliftId = this.readId(this.createExercise(this.coachToken, "Deadlift"));

        this.updateExercise(this.coachToken, deadliftId, "Back Squat").andExpect(status().isConflict());
    }

    // The exercise's own name must not count as a duplicate, or every edit that keeps the name would fail
    @Test
    void updateAllowsKeepingOrRecasingOwnName() throws Exception
    {
        long squatId = this.readId(this.createExercise(this.coachToken, "Back Squat"));

        this.updateExercise(this.coachToken, squatId, "Back Squat").andExpect(status().isOk());
        this.updateExercise(this.coachToken, squatId, "BACK SQUAT")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("BACK SQUAT"));
    }

    private ResultActions createExercise(String token, String name) throws Exception
    {
        return this.mockMvc.perform(post("/api/coach/exercises")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(this.exerciseJson(name)));
    }

    private ResultActions updateExercise(String token, long id, String name) throws Exception
    {
        return this.mockMvc.perform(put("/api/coach/exercises/{id}", id)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(this.exerciseJson(name)));
    }

    private String exerciseJson(String name)
    {
        return """
            {
                "name": "%s",
                "description": "Test exercise",
                "barbellExercise": true,
                "measureType": "REPS",
                "sets": [{"weight": 100, "reps": 5}]
            }
            """.formatted(name);
    }

    private String registerAndLoginCoach() throws Exception
    {
        String email = "coach-" + UUID.randomUUID() + "@test.com";

        this.mockMvc.perform(post("/api/auth/coach/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email": "%s", "displayName": "Test Coach", "password": "%s"}
                    """.formatted(email, PASSWORD)))
            .andExpect(status().isCreated());

        String response = this.mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email": "%s", "password": "%s"}
                    """.formatted(email, PASSWORD)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return JsonPath.read(response, "$.accessToken");
    }

    private long readId(ResultActions result) throws Exception
    {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(json, "$.id");
        return id.longValue();
    }
}
