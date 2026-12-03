package com.workout.backend.controller.athlete;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for an athlete joining a group with an invite code after sign-up, including the rule that the code has to come from their own coach.
 */
class AthleteGroupControllerTests extends ApiIntegrationTest
{
    private CoachSetup coach;
    private AthleteLogin athlete;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coach = this.createCoachWithGroup();
        this.athlete = this.registerAndLoginAthlete(this.coach.inviteCode());
    }

    @Test
    void joinMovesTheAthleteIntoAnotherOfTheirCoachsGroups() throws Exception
    {
        String otherGroup = this.createGroup(this.coach.token(), "Other Group", this.coach.scheduleId());
        long otherGroupId = this.readId(otherGroup);

        this.join(this.athlete.token(), JsonPath.read(otherGroup, "$.inviteCode"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(otherGroupId))
            .andExpect(jsonPath("$.name").value("Other Group"));

        this.assertAthleteIsInGroup(otherGroupId);
    }

    @Test
    void joinLetsARemovedAthleteLogAgain() throws Exception
    {
        this.mockMvc.perform(delete("/api/coach/athletes/{id}/group", this.athlete.id())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isNoContent());

        this.performCompleteWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isNotFound());

        this.join(this.athlete.token(), this.coach.inviteCode())
            .andExpect(status().isOk());

        this.performCompleteWorkout(this.athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isCreated());
    }

    // Joining another coach's group would hand that coach this athlete's history, so it's treated like a bad code
    @Test
    void joinRejectsAnotherCoachsCode() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();
        String theirGroup = this.createGroup(otherCoachToken, "Their Group", null);

        this.join(this.athlete.token(), JsonPath.read(theirGroup, "$.inviteCode"))
            .andExpect(status().isNotFound());

        this.assertAthleteIsInGroup(this.coach.groupId());
    }

    @Test
    void joinRejectsAnUnknownCode() throws Exception
    {
        this.join(this.athlete.token(), UUID.randomUUID().toString())
            .andExpect(status().isNotFound());
    }

    @Test
    void joinRejectsAMissingCode() throws Exception
    {
        this.mockMvc.perform(post("/api/athlete/group/join")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athlete.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void joinReturnsForbiddenForCoachToken() throws Exception
    {
        this.join(this.coach.token(), this.coach.inviteCode())
            .andExpect(status().isForbidden());
    }

    @Test
    void joinReturnsUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(post("/api/athlete/group/join")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"inviteCode\": \"%s\"}".formatted(this.coach.inviteCode())))
            .andExpect(status().isUnauthorized());
    }

    private ResultActions join(String token, String inviteCode) throws Exception
    {
        return this.mockMvc.perform(post("/api/athlete/group/join")
            .header(HttpHeaders.AUTHORIZATION, this.bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"inviteCode\": \"%s\"}".formatted(inviteCode)));
    }

    private void assertAthleteIsInGroup(long groupId) throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(jsonPath("$[0].id").value(this.athlete.id()))
            .andExpect(jsonPath("$[0].athleteGroup.id").value(groupId));
    }
}
