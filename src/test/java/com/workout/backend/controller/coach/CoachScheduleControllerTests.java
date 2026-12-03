package com.workout.backend.controller.coach;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for the optional start and end dates on a schedule. Whether logging respects them is covered in AthleteRoutineControllerTests.
 */
class CoachScheduleControllerTests extends ApiIntegrationTest
{
    private static final LocalDate START = LocalDate.of(2026, 1, 5);
    private static final LocalDate END = LocalDate.of(2026, 3, 29);

    private CoachSetup coach;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coach = this.createCoachWithGroup();
    }

    @Test
    void createStoresTheDateRange() throws Exception
    {
        this.createSchedule(START, END)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.startDate").value("2026-01-05"))
            .andExpect(jsonPath("$.endDate").value("2026-03-29"));
    }

    @Test
    void createWithoutDatesLeavesBothEndsOpen() throws Exception
    {
        this.createSchedule(null, null)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.startDate").doesNotExist())
            .andExpect(jsonPath("$.endDate").doesNotExist());
    }

    @Test
    void createAllowsAOneDaySchedule() throws Exception
    {
        this.createSchedule(START, START)
            .andExpect(status().isCreated());
    }

    @Test
    void createRejectsAnEndBeforeTheStart() throws Exception
    {
        this.createSchedule(END, START)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.dateRangeValid").value("endDate must be on or after startDate"));
    }

    @Test
    void updateChangesAndClearsTheDateRange() throws Exception
    {
        this.updateSchedule(START, END)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.startDate").value("2026-01-05"))
            .andExpect(jsonPath("$.endDate").value("2026-03-29"));

        this.updateSchedule(null, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.startDate").doesNotExist())
            .andExpect(jsonPath("$.endDate").doesNotExist());
    }

    @Test
    void updateRejectsAnEndBeforeTheStart() throws Exception
    {
        this.updateSchedule(END, START)
            .andExpect(status().isBadRequest());
    }

    private ResultActions createSchedule(LocalDate startDate, LocalDate endDate) throws Exception
    {
        return this.mockMvc.perform(post("/api/coach/schedules")
            .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token()))
            .contentType(MediaType.APPLICATION_JSON)
            .content(this.everyDayScheduleJson(this.coach.routineId(), startDate, endDate)));
    }

    private ResultActions updateSchedule(LocalDate startDate, LocalDate endDate) throws Exception
    {
        return this.mockMvc.perform(put("/api/coach/schedules/{id}", this.coach.scheduleId())
            .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token()))
            .contentType(MediaType.APPLICATION_JSON)
            .content(this.everyDayScheduleJson(this.coach.routineId(), startDate, endDate)));
    }
}
