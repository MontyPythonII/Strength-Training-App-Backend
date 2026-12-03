package com.workout.backend.controller.athlete;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for athletes reading their own progress. A second athlete in the same group logs heavier sets so every test also proves only the caller's own logs are counted.
 */
class AthleteProgressControllerTests extends ApiIntegrationTest
{
    private CoachSetup coach;
    private AthleteLogin athlete;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coach = this.createCoachWithGroup();
        this.athlete = this.registerAndLoginAthlete(this.coach.inviteCode());
        this.completeWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), "{\"weight\": 100, \"reps\": 5}, {\"weight\": 110, \"reps\": 3}", "UTC");

        AthleteLogin groupmate = this.registerAndLoginAthlete(this.coach.inviteCode());
        this.completeWorkout(groupmate.token(), this.coach.routineId(), this.coach.exerciseId(), "{\"weight\": 300, \"reps\": 10}", "UTC");
    }

    @Test
    void averagedProgressCoversOnlyOwnLogs() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/progress/{exerciseName}", EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].exerciseName").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[0].averagedWeight").value(105.0))
            .andExpect(jsonPath("$[0].averagedReps").value(4));
    }

    @Test
    void maxProgressCoversOnlyOwnLogs() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/progress/{exerciseName}/max", EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].maxWeight").value(110.0))
            .andExpect(jsonPath("$[0].maxReps").value(5));
    }

    @Test
    void completedListsOwnSetsAlongsideThePlan() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/completed/{exerciseName}", EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].sets.length()").value(2))
            .andExpect(jsonPath("$[0].sets[1].weight").value(110))
            .andExpect(jsonPath("$[0].plannedSets[0].weight").value(100))
            .andExpect(jsonPath("$[0].plannedSets[0].reps").value(5));
    }

    @Test
    void loggedExercisesListsOwnExerciseNames() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/logged-exercises")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0]").value(EXERCISE_NAME));
    }

    @Test
    void everythingIsEmptyForAnAthleteWhoHasNotLogged() throws Exception
    {
        AthleteLogin newcomer = this.registerAndLoginAthlete(this.coach.inviteCode());

        for (String url : this.ownUrls())
        {
            this.mockMvc.perform(get(url)
                    .header(HttpHeaders.AUTHORIZATION, this.bearer(newcomer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        }
    }

    @Test
    void endpointsReturnForbiddenForCoachToken() throws Exception
    {
        for (String url : this.ownUrls())
        {
            this.mockMvc.perform(get(url)
                    .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void endpointsReturnUnauthorizedWithoutToken() throws Exception
    {
        for (String url : this.ownUrls())
        {
            this.mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());
        }
    }

    private List<String> ownUrls()
    {
        return List.of(
            "/api/athlete/logged-exercises",
            "/api/athlete/progress/" + EXERCISE_NAME,
            "/api/athlete/progress/" + EXERCISE_NAME + "/max",
            "/api/athlete/completed/" + EXERCISE_NAME
        );
    }
}
