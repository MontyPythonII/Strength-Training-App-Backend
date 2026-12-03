package com.workout.backend.controller.athlete;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for logging a workout: the schedule's start and end dates are enforced, and the coach's plan is copied into the log at that moment. Date ranges sit at least two days from today so a test running over midnight can't flip the result. The exact boundaries are covered in ScheduleTests.
 */
class AthleteRoutineControllerTests extends ApiIntegrationTest
{
    private CoachSetup coach;
    private AthleteLogin athlete;
    private LocalDate today;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coach = this.createCoachWithGroup();
        this.athlete = this.registerAndLoginAthlete(this.coach.inviteCode());
        this.today = LocalDate.now(ZoneOffset.UTC);
    }

    @Test
    void completeIsRejectedAfterTheScheduleHasEnded() throws Exception
    {
        this.setScheduleDates(this.today.minusDays(10), this.today.minusDays(2));

        this.performCompleteWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(containsString("not running")));
    }

    @Test
    void completeIsRejectedBeforeTheScheduleStarts() throws Exception
    {
        this.setScheduleDates(this.today.plusDays(2), null);

        this.performCompleteWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isConflict());
    }

    @Test
    void completeWorksInsideTheScheduleDates() throws Exception
    {
        this.setScheduleDates(this.today.minusDays(2), this.today.plusDays(2));

        this.performCompleteWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isCreated());
    }

    @Test
    void completeCopiesThePlannedSetsIntoTheLog() throws Exception
    {
        this.performCompleteWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), "{\"weight\": 95, \"reps\": 4}", "UTC")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.completedOn").exists())
            .andExpect(jsonPath("$.exercises[0].sets[0].weight").value(95))
            .andExpect(jsonPath("$.exercises[0].plannedSets.length()").value(1))
            .andExpect(jsonPath("$.exercises[0].plannedSets[0].setNumber").value(1))
            .andExpect(jsonPath("$.exercises[0].plannedSets[0].weight").value(100))
            .andExpect(jsonPath("$.exercises[0].plannedSets[0].reps").value(5));
    }

    // The whole point of the snapshot: the coach changing the exercise afterwards must not rewrite what was planned on the day
    @Test
    void plannedSetsInALogDoNotChangeWhenTheCoachEditsTheExercise() throws Exception
    {
        this.completeWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC");

        String editedExercise = """
            {
                "name": "%s",
                "description": "Test exercise",
                "barbellExercise": true,
                "measureType": "REPS",
                "sets": [{"weight": 150, "reps": 3}, {"weight": 150, "reps": 3}]
            }
            """.formatted(EXERCISE_NAME);

        this.mockMvc.perform(put("/api/coach/exercises/{id}", this.coach.exerciseId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(editedExercise))
            .andExpect(status().isOk());

        this.mockMvc.perform(get("/api/athlete/completed-routines")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token())))
            .andExpect(jsonPath("$[0].exercises[0].plannedSets.length()").value(1))
            .andExpect(jsonPath("$[0].exercises[0].plannedSets[0].weight").value(100))
            .andExpect(jsonPath("$[0].exercises[0].plannedSets[0].reps").value(5));
    }

    private void setScheduleDates(LocalDate startDate, LocalDate endDate) throws Exception
    {
        this.mockMvc.perform(put("/api/coach/schedules/{id}", this.coach.scheduleId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(this.everyDayScheduleJson(this.coach.routineId(), startDate, endDate)))
            .andExpect(status().isOk());
    }
}
