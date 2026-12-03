package com.workout.backend.controller.coach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
 * Integration tests for the coach group endpoints added on top of plain CRUD: regenerating the invite code, the daily attendance view and the list of exercises a group has logged. Group progress is covered in CoachAthleteControllerTests.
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

    @Test
    void attendanceListsEveryMemberByNameWithTheirLogForTheDay() throws Exception
    {
        // Registered in reverse order so the alphabetical sort in the response is actually tested
        AthleteLogin zed = this.registerNamedAthlete("Zed");
        AthleteLogin amy = this.registerNamedAthlete("Amy");

        String log = this.completeWorkout(amy.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC");
        String day = JsonPath.read(log, "$.completedOn");

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/attendance", this.coach.groupId())
                .param("date", day)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].athleteId").value(amy.id()))
            .andExpect(jsonPath("$[0].displayName").value("Amy"))
            .andExpect(jsonPath("$[0].completedRoutine.id").value(this.readId(log)))
            .andExpect(jsonPath("$[0].completedRoutine.exercises[0].name").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[1].athleteId").value(zed.id()))
            .andExpect(jsonPath("$[1].displayName").value("Zed"))
            .andExpect(jsonPath("$[1].completedRoutine").doesNotExist());
    }

    @Test
    void attendanceOnADayWithNoLogsShowsEveryoneAsNotTrained() throws Exception
    {
        AthleteLogin athlete = this.registerAndLoginAthlete(this.coach.inviteCode());
        String log = this.completeWorkout(athlete.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC");
        LocalDate weekBefore = LocalDate.parse(JsonPath.read(log, "$.completedOn")).minusDays(7);

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/attendance", this.coach.groupId())
                .param("date", weekBefore.toString())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].athleteId").value(athlete.id()))
            .andExpect(jsonPath("$[0].completedRoutine").doesNotExist());
    }

    @Test
    void attendanceLeavesOutAthletesInTheCoachsOtherGroups() throws Exception
    {
        AthleteLogin member = this.registerAndLoginAthlete(this.coach.inviteCode());

        String otherGroup = this.createGroup(this.coach.token(), "Other Group", this.coach.scheduleId());
        AthleteLogin outsider = this.registerAndLoginAthlete(JsonPath.read(otherGroup, "$.inviteCode"));
        String log = this.completeWorkout(outsider.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC");

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/attendance", this.coach.groupId())
                .param("date", JsonPath.<String>read(log, "$.completedOn"))
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].athleteId").value(member.id()));
    }

    @Test
    void attendanceRejectsAMissingOrMalformedDate() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/attendance", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isBadRequest());

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/attendance", this.coach.groupId())
                .param("date", "2026-13-45")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isBadRequest());
    }

    @Test
    void attendanceReturnsNotFoundForAnotherCoachsGroup() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/attendance", this.coach.groupId())
                .param("date", "2026-01-01")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    @Test
    void loggedExercisesListsWhatTheGroupsMembersHaveLogged() throws Exception
    {
        AthleteLogin member = this.registerAndLoginAthlete(this.coach.inviteCode());
        this.completeWorkout(member.token(), this.coach.routineId(), this.coach.exerciseId(), PLANNED_SETS_JSON, "UTC");

        // An athlete in another group logs a different exercise, which must not show up for this group
        long deadliftId = this.createExercise(this.coach.token(), "Deadlift");
        long deadliftRoutineId = this.createRoutine(this.coach.token(), deadliftId);
        long deadliftScheduleId = this.createEveryDaySchedule(this.coach.token(), deadliftRoutineId);
        String otherGroup = this.createGroup(this.coach.token(), "Deadlift Group", deadliftScheduleId);
        AthleteLogin outsider = this.registerAndLoginAthlete(JsonPath.read(otherGroup, "$.inviteCode"));
        this.completeWorkout(outsider.token(), deadliftRoutineId, deadliftId, PLANNED_SETS_JSON, "UTC");

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/logged-exercises", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coach.token())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0]").value(EXERCISE_NAME));
    }

    @Test
    void loggedExercisesReturnsNotFoundForAnotherCoachsGroup() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/logged-exercises", this.coach.groupId())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    private AthleteLogin registerNamedAthlete(String displayName) throws Exception
    {
        String email = this.uniqueEmail(displayName.toLowerCase());
        long id = this.registerAthlete(this.coach.inviteCode(), email, displayName);

        return new AthleteLogin(id, email, this.login(email));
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
