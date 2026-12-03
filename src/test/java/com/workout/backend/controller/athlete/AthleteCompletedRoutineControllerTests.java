package com.workout.backend.controller.athlete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for athletes reading, correcting and deleting their own logged workouts.
 */
class AthleteCompletedRoutineControllerTests extends ApiIntegrationTest
{
    private CoachSetup coach;
    private AthleteLogin athlete;
    private long completedRoutineId;
    private long completedExerciseId;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coach = this.createCoachWithGroup();
        this.athlete = this.registerAndLoginAthlete(this.coach.inviteCode());

        String log = this.completeWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), "{\"weight\": 100, \"reps\": 5}, {\"weight\": 110, \"reps\": 3}", "UTC");
        this.completedRoutineId = this.readId(log);
        this.completedExerciseId = this.readLong(log, "$.exercises[0].id");
    }

    @Test
    void listReturnsOwnLogsNewestFirst() throws Exception
    {
        AthleteLogin other = this.registerAndLoginAthlete(this.coach.inviteCode());

        // UTC-12 and UTC+14 always fall on different days, with UTC+14 the later one
        this.completeWorkout(other.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "-12:00");
        this.completeWorkout(other.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "+14:00");

        String response = this.mockMvc.perform(get("/api/athlete/completed-routines")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(other.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andReturn()
            .getResponse()
            .getContentAsString();

        String newer = JsonPath.read(response, "$[0].completedOn");
        String older = JsonPath.read(response, "$[1].completedOn");
        assertThat(LocalDate.parse(newer)).isAfter(LocalDate.parse(older));
    }

    @Test
    void replaceSetsCorrectsALoggedExercise() throws Exception
    {
        // The 110 was a typo for 100
        this.replaceSets(this.athlete.token(), this.completedRoutineId, this.completedExerciseId, "{\"weight\": 100, \"reps\": 5}, {\"weight\": 100, \"reps\": 3}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(this.completedExerciseId))
            .andExpect(jsonPath("$.sets.length()").value(2))
            .andExpect(jsonPath("$.sets[0].setNumber").value(1))
            .andExpect(jsonPath("$.sets[1].setNumber").value(2))
            .andExpect(jsonPath("$.sets[1].weight").value(100))
            .andExpect(jsonPath("$.sets[1].id").exists())
            // Fixing what was done doesn't touch what was planned
            .andExpect(jsonPath("$.plannedSets.length()").value(1))
            .andExpect(jsonPath("$.plannedSets[0].weight").value(100));

        // Progress reads the stored sets, so it shows the corrected value
        this.mockMvc.perform(get("/api/athlete/progress/{exerciseName}/max", EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(jsonPath("$[0].maxWeight").value(100.0));
    }

    @Test
    void replaceSetsCanChangeHowManySetsThereAre() throws Exception
    {
        this.replaceSets(this.athlete.token(), this.completedRoutineId, this.completedExerciseId, "{\"weight\": 100, \"reps\": 5}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sets.length()").value(1));
    }

    @Test
    void replaceSetsReturnsNotFoundForAnotherAthletesLog() throws Exception
    {
        AthleteLogin other = this.registerAndLoginAthlete(this.coach.inviteCode());

        this.replaceSets(other.token(), this.completedRoutineId, this.completedExerciseId, PLANNED_SETS_JSON)
            .andExpect(status().isNotFound());

        this.mockMvc.perform(get("/api/athlete/completed-routines")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(jsonPath("$[0].exercises[0].sets.length()").value(2));
    }

    // Pairing your own log id with an exercise from someone else's log must not reach their exercise
    @Test
    void replaceSetsReturnsNotFoundForAnExerciseFromADifferentLog() throws Exception
    {
        AthleteLogin other = this.registerAndLoginAthlete(this.coach.inviteCode());
        String otherLog = this.completeWorkout(other.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC");
        long otherExerciseId = this.readLong(otherLog, "$.exercises[0].id");

        this.replaceSets(this.athlete.token(), this.completedRoutineId, otherExerciseId, PLANNED_SETS_JSON)
            .andExpect(status().isNotFound());
    }

    @Test
    void replaceSetsRejectsAnEmptyOrInvalidList() throws Exception
    {
        this.replaceSets(this.athlete.token(), this.completedRoutineId, this.completedExerciseId, "")
            .andExpect(status().isBadRequest());

        this.replaceSets(this.athlete.token(), this.completedRoutineId, this.completedExerciseId, "{\"weight\": 100, \"reps\": 0}")
            .andExpect(status().isBadRequest());
    }

    @Test
    void deleteRemovesTheLogAndFreesUpTheDay() throws Exception
    {
        this.mockMvc.perform(delete("/api/athlete/completed-routines/{id}", this.completedRoutineId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(status().isNoContent());

        this.mockMvc.perform(get("/api/athlete/completed-routines")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(jsonPath("$.length()").value(0));

        // One log per day, so this only succeeds because the deleted one is gone
        this.performCompleteWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isCreated());
    }

    @Test
    void deleteReturnsNotFoundForAnotherAthletesLog() throws Exception
    {
        AthleteLogin other = this.registerAndLoginAthlete(this.coach.inviteCode());

        this.mockMvc.perform(delete("/api/athlete/completed-routines/{id}", this.completedRoutineId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(other.token())))
            .andExpect(status().isNotFound());

        this.mockMvc.perform(get("/api/athlete/completed-routines")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void endpointsReturnForbiddenForCoachToken() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/completed-routines")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isForbidden());

        this.replaceSets(this.coach.token(), this.completedRoutineId, this.completedExerciseId, PLANNED_SETS_JSON)
            .andExpect(status().isForbidden());

        this.mockMvc.perform(delete("/api/athlete/completed-routines/{id}", this.completedRoutineId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isForbidden());
    }

    @Test
    void endpointsReturnUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/completed-routines"))
            .andExpect(status().isUnauthorized());

        this.mockMvc.perform(delete("/api/athlete/completed-routines/{id}", this.completedRoutineId))
            .andExpect(status().isUnauthorized());
    }

    private ResultActions replaceSets(String token, long completedRoutineId, long completedExerciseId, String setsJson) throws Exception
    {
        return this.mockMvc.perform(put("/api/athlete/completed-routines/{id}/exercises/{exerciseId}", completedRoutineId, completedExerciseId)
            .header(HttpHeaders.AUTHORIZATION, this.bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"completedSets\": [%s]}".formatted(setsJson)));
    }
}
