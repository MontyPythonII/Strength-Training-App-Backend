package com.workout.backend.controller.coach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for the coach group endpoints added on top of plain CRUD: regenerating the invite code. Group progress is covered in CoachAthleteControllerTests.
 */
class CoachAthleteGroupControllerTests extends ApiIntegrationTest
{
    private CoachSetup coach;

    @BeforeEach
    void setUp() throws Exception
    {
        this.coach = this.createCoachWithGroup();
    }

    @Test
    void regenerateInviteCodeReplacesTheOldCode() throws Exception
    {
        String response = this.mockMvc.perform(post("/api/coach/athlete-groups/{id}/invite-code", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(this.coach.groupId()))
            .andReturn()
            .getResponse()
            .getContentAsString();

        String newCode = JsonPath.read(response, "$.inviteCode");
        assertThat(newCode).isNotEqualTo(this.coach.inviteCode());

        this.performRegisterAthlete(this.coach.inviteCode())
            .andExpect(status().isNotFound());

        this.performRegisterAthlete(newCode)
            .andExpect(status().isCreated());
    }

    @Test
    void regenerateInviteCodeKeepsExistingMembers() throws Exception
    {
        AthleteLogin athlete = this.registerAndLoginAthlete(this.coach.inviteCode());

        this.mockMvc.perform(post("/api/coach/athlete-groups/{id}/invite-code", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isOk());

        this.mockMvc.perform(get("/api/coach/athletes/{groupId}", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(athlete.id()));
    }

    @Test
    void regenerateInviteCodeReturnsNotFoundForAnotherCoachsGroup() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(post("/api/coach/athlete-groups/{id}/invite-code", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());

        // The real code still works, so the other coach's attempt changed nothing
        this.performRegisterAthlete(this.coach.inviteCode())
            .andExpect(status().isCreated());
    }

    @Test
    void regenerateInviteCodeReturnsForbiddenForAthleteToken() throws Exception
    {
        AthleteLogin athlete = this.registerAndLoginAthlete(this.coach.inviteCode());

        this.mockMvc.perform(post("/api/coach/athlete-groups/{id}/invite-code", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(athlete.token())))
            .andExpect(status().isForbidden());
    }









    // Not the base helper, because these tests need to see a rejected sign-up
    private ResultActions performRegisterAthlete(String inviteCode) throws Exception
    {
        String body = """
            {"inviteCode": "%s", "email": "%s", "displayName": "Test Athlete", "password": "%s"}
            """.formatted(inviteCode, this.uniqueEmail("athlete"), PASSWORD);

        return this.mockMvc.perform(post("/api/auth/athlete/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }
}
