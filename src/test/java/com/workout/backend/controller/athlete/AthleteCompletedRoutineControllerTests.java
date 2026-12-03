package com.workout.backend.controller.athlete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for athletes reading their own logged workouts.
 */
class AthleteCompletedRoutineControllerTests extends ApiIntegrationTest
{
    private CoachSetup coach;
    private AthleteLogin athlete;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coach = this.createCoachWithGroup();
        this.athlete = this.registerAndLoginAthlete(this.coach.inviteCode());

        this.completeWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), "{\"weight\": 100, \"reps\": 5}, {\"weight\": 110, \"reps\": 3}", "UTC");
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
    void endpointsReturnForbiddenForCoachToken() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/completed-routines")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isForbidden());
    }

    @Test
    void endpointsReturnUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(get("/api/athlete/completed-routines"))
            .andExpect(status().isUnauthorized());
    }

}
