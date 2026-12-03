package com.workout.backend.controller.coach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.support.ApiIntegrationTest;

/**
 * Integration tests for the coach athlete endpoints: listing athletes and moving them between groups, reading an athlete's or a group's exercise progress, and reading or deleting an athlete's logged workouts. Data is built through the real API so each test covers the whole flow from sign-up to the response.
 */
class CoachAthleteControllerTests extends ApiIntegrationTest
{
    private String coachToken;
    private String athleteToken;
    private String athleteEmail;
    private long athleteId;
    private long groupId;
    private String inviteCode;
    private long routineId;
    private long exerciseId;
    private long scheduleId;
    private long completedRoutineId;

    // Every test gets its own coach and athlete so tests never see each other's rows in the shared container
    @BeforeEach
    void setUp() throws Exception
    {
        CoachSetup coach = this.createCoachWithGroup();
        this.coachToken = coach.token();
        this.exerciseId = coach.exerciseId();
        this.routineId = coach.routineId();
        this.scheduleId = coach.scheduleId();
        this.groupId = coach.groupId();
        this.inviteCode = coach.inviteCode();

        AthleteLogin athlete = this.registerAndLoginAthlete(this.inviteCode);
        this.athleteId = athlete.id();
        this.athleteEmail = athlete.email();
        this.athleteToken = athlete.token();

        String log = this.completeWorkout(this.athleteToken, this.routineId, this.exerciseId, "{\"weight\": 100, \"reps\": 5}, {\"weight\": 110, \"reps\": 3}", "UTC");
        this.completedRoutineId = this.readId(log);
    }

    @Test
    void listAthletesReturnsCoachsAthletesWithTheirGroup() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(this.athleteId))
            .andExpect(jsonPath("$[0].displayName").value("Test Athlete"))
            .andExpect(jsonPath("$[0].email").value(this.athleteEmail))
            .andExpect(jsonPath("$[0].athleteGroup.id").value(this.groupId))
            .andExpect(jsonPath("$[0].athleteGroup.name").value("Test Group"));
    }

    @Test
    void listAthletesExcludesAnotherCoachsAthletes() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athletes")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    // Removing an athlete keeps them on the coach's roster, so they should still be listed with no group
    @Test
    void listAthletesIncludesAthleteRemovedFromGroup() throws Exception
    {
        this.mockMvc.perform(delete("/api/coach/athletes/{id}/group", this.athleteId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isNoContent());

        this.mockMvc.perform(get("/api/coach/athletes")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(this.athleteId))
            .andExpect(jsonPath("$[0].athleteGroup").doesNotExist());
    }

    @Test
    void listAthletesFromGroupReturnsOnlyThatGroupsAthletes() throws Exception
    {
        String otherGroup = this.createGroup(this.coachToken, "Other Group", null);
        long otherAthleteId = this.registerAthlete(JsonPath.read(otherGroup, "$.inviteCode"), this.uniqueEmail("other-athlete"));

        this.mockMvc.perform(get("/api/coach/athletes/{groupId}", this.groupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(this.athleteId));

        this.mockMvc.perform(get("/api/coach/athletes/{groupId}", this.readId(otherGroup))
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(otherAthleteId));
    }

    @Test
    void listAthletesFromGroupReturnsEmptyForAnotherCoachsGroup() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athletes/{groupId}", this.groupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listEndpointsReturnForbiddenForAthleteToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());

        this.mockMvc.perform(get("/api/coach/athletes/{groupId}", this.groupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void listEndpointsReturnUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes"))
            .andExpect(status().isUnauthorized());

        this.mockMvc.perform(get("/api/coach/athletes/{groupId}", this.groupId))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsAveragedProgressForOwnAthlete() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].exerciseName").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[0].measureType").value("REPS"))
            .andExpect(jsonPath("$[0].barbellExercise").value(true))
            .andExpect(jsonPath("$[0].completedAt").exists())
            // Sets were 100x5 and 110x3
            .andExpect(jsonPath("$[0].averagedWeight").value(105.0))
            .andExpect(jsonPath("$[0].averagedReps").value(4))
            .andExpect(jsonPath("$[0].averagedDistance").doesNotExist())
            .andExpect(jsonPath("$[0].averagedTimeSeconds").doesNotExist());
    }

    @Test
    void returnsEmptyListForExerciseNeverLogged() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}", this.athleteId, "Deadlift")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void returnsNotFoundForAnotherCoachsAthlete() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    @Test
    void returnsForbiddenForAthleteToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void returnsUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}", this.athleteId, EXERCISE_NAME))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsMaxProgressForOwnAthlete() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}/max", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].exerciseName").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[0].measureType").value("REPS"))
            .andExpect(jsonPath("$[0].barbellExercise").value(true))
            .andExpect(jsonPath("$[0].completedAt").exists())
            // Sets were 100x5 and 110x3, so the best weight and best reps come from different sets
            .andExpect(jsonPath("$[0].maxWeight").value(110.0))
            .andExpect(jsonPath("$[0].maxReps").value(5))
            .andExpect(jsonPath("$[0].maxDistance").doesNotExist())
            .andExpect(jsonPath("$[0].maxTimeSeconds").doesNotExist());
    }

    @Test
    void maxProgressReturnsEmptyListForExerciseNeverLogged() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}/max", this.athleteId, "Deadlift")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void maxProgressReturnsNotFoundForAnotherCoachsAthlete() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}/max", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    @Test
    void maxProgressReturnsForbiddenForAthleteToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}/max", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void maxProgressReturnsUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}/max", this.athleteId, EXERCISE_NAME))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void groupAveragedProgressPoolsEveryAthletesSetsForTheDay() throws Exception
    {
        this.addSecondAthleteWorkout();

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].exerciseName").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[0].measureType").value("REPS"))
            .andExpect(jsonPath("$[0].barbellExercise").value(true))
            .andExpect(jsonPath("$[0].completedOn").exists())
            // Sets were 100x5, 110x3 and 120x4. Averaging each athlete first would give 112.5 instead
            .andExpect(jsonPath("$[0].averagedWeight").value(110.0))
            .andExpect(jsonPath("$[0].averagedReps").value(4))
            .andExpect(jsonPath("$[0].averagedDistance").doesNotExist())
            .andExpect(jsonPath("$[0].averagedTimeSeconds").doesNotExist());
    }

    @Test
    void groupMaxProgressTakesTheBestValueAcrossAthletes() throws Exception
    {
        this.addSecondAthleteWorkout();

        // Best weight comes from the second athlete's 120x4, best reps from the first athlete's 100x5
        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}/max", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].exerciseName").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[0].completedOn").exists())
            .andExpect(jsonPath("$[0].maxWeight").value(120.0))
            .andExpect(jsonPath("$[0].maxReps").value(5))
            .andExpect(jsonPath("$[0].maxDistance").doesNotExist())
            .andExpect(jsonPath("$[0].maxTimeSeconds").doesNotExist());
    }

    @Test
    void groupProgressGivesEachDayItsOwnEntryOldestFirst() throws Exception
    {
        // Takes the setUp athlete out so the only workouts left are the two below
        this.removeFromGroup(this.athleteId);

        // UTC-12 and UTC+14 are 26 hours apart, so these always land on different days with UTC-12 first
        this.addAthleteWorkout(this.inviteCode, "{\"weight\": 200, \"reps\": 1}", "-12:00");
        this.addAthleteWorkout(this.inviteCode, "{\"weight\": 300, \"reps\": 1}", "+14:00");

        String response = this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].averagedWeight").value(200.0))
            .andExpect(jsonPath("$[1].averagedWeight").value(300.0))
            .andReturn()
            .getResponse()
            .getContentAsString();

        String firstDay = JsonPath.read(response, "$[0].completedOn");
        String secondDay = JsonPath.read(response, "$[1].completedOn");
        assertThat(LocalDate.parse(firstDay)).isBefore(LocalDate.parse(secondDay));
    }

    @Test
    void groupProgressIgnoresAthletesInTheCoachsOtherGroups() throws Exception
    {
        String otherGroup = this.createGroup(this.coachToken, "Other Group", this.scheduleId);
        this.addAthleteWorkout(JsonPath.read(otherGroup, "$.inviteCode"), "{\"weight\": 500, \"reps\": 1}", "UTC");

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].averagedWeight").value(105.0));

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}/max", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].maxWeight").value(110.0));
    }

    @Test
    void groupProgressDropsAthletesRemovedFromTheGroup() throws Exception
    {
        this.removeFromGroup(this.athleteId);

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}/max", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void groupProgressReturnsEmptyListForExerciseNeverLogged() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, "Deadlift")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}/max", this.groupId, "Deadlift")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void groupProgressReturnsNotFoundForAnotherCoachsGroup() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}/max", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    @Test
    void groupProgressReturnsForbiddenForAthleteToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}/max", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void groupProgressReturnsUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME))
            .andExpect(status().isUnauthorized());

        this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}/max", this.groupId, EXERCISE_NAME))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void completedReturnsEachLoggedSetForOwnAthlete() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed/{exerciseName}", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[0].measureType").value("REPS"))
            .andExpect(jsonPath("$[0].barbellExercise").value(true))
            .andExpect(jsonPath("$[0].sets.length()").value(2))
            .andExpect(jsonPath("$[0].sets[0].setNumber").value(1))
            .andExpect(jsonPath("$[0].sets[0].weight").value(100))
            .andExpect(jsonPath("$[0].sets[0].reps").value(5))
            .andExpect(jsonPath("$[0].sets[1].setNumber").value(2))
            .andExpect(jsonPath("$[0].sets[1].weight").value(110))
            .andExpect(jsonPath("$[0].sets[1].reps").value(3));
    }

    @Test
    void completedReturnsEmptyListForExerciseNeverLogged() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed/{exerciseName}", this.athleteId, "Deadlift")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void completedReturnsNotFoundForAnotherCoachsAthlete() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed/{exerciseName}", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    @Test
    void completedReturnsForbiddenForAthleteToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed/{exerciseName}", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void completedReturnsUnauthorizedWithoutToken() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed/{exerciseName}", this.athleteId, EXERCISE_NAME))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void assignToGroupMovesAthleteIntoAnotherOfTheCoachsGroups() throws Exception
    {
        long otherGroupId = this.readId(this.createGroup(this.coachToken, "Other Group", this.scheduleId));

        this.mockMvc.perform(put("/api/coach/athletes/{id}/group/{groupId}", this.athleteId, otherGroupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(this.athleteId))
            .andExpect(jsonPath("$.athleteGroup.id").value(otherGroupId));

        this.mockMvc.perform(get("/api/coach/athletes/{groupId}", this.groupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    // Before this endpoint, a removed athlete had no schedule and nothing could put them back in a group
    @Test
    void assignToGroupLetsARemovedAthleteLogAgain() throws Exception
    {
        AthleteLogin athlete = this.registerAndLoginAthlete(this.inviteCode);
        this.removeFromGroup(athlete.id());

        this.performCompleteWorkout(athlete.token(), this.routineId, this.exerciseId, PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isNotFound());

        this.mockMvc.perform(put("/api/coach/athletes/{id}/group/{groupId}", athlete.id(), this.groupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk());

        this.performCompleteWorkout(athlete.token(), this.routineId, this.exerciseId, PLANNED_SETS_JSON, "UTC")
            .andExpect(status().isCreated());
    }

    @Test
    void assignToGroupReturnsNotFoundForAnotherCoachsGroup() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();
        long theirGroupId = this.readId(this.createGroup(otherCoachToken, "Their Group", null));

        this.mockMvc.perform(put("/api/coach/athletes/{id}/group/{groupId}", this.athleteId, theirGroupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isNotFound());

        this.mockMvc.perform(get("/api/coach/athletes")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(jsonPath("$[0].athleteGroup.id").value(this.groupId));
    }

    @Test
    void assignToGroupReturnsNotFoundForAnotherCoachsAthlete() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();
        long theirGroupId = this.readId(this.createGroup(otherCoachToken, "Their Group", null));

        this.mockMvc.perform(put("/api/coach/athletes/{id}/group/{groupId}", this.athleteId, theirGroupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    @Test
    void assignToGroupReturnsForbiddenForAthleteToken() throws Exception
    {
        this.mockMvc.perform(put("/api/coach/athletes/{id}/group/{groupId}", this.athleteId, this.groupId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.athleteToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void completedRoutinesListsTheAthletesLogsWithWhatWasPlanned() throws Exception
    {
        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed-routines", this.athleteId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(this.completedRoutineId))
            .andExpect(jsonPath("$[0].name").value("Leg Day"))
            .andExpect(jsonPath("$[0].completedOn").exists())
            .andExpect(jsonPath("$[0].exercises[0].name").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[0].exercises[0].sets.length()").value(2))
            // The coach planned 100x5 and the athlete did 100x5 then 110x3
            .andExpect(jsonPath("$[0].exercises[0].plannedSets.length()").value(1))
            .andExpect(jsonPath("$[0].exercises[0].plannedSets[0].weight").value(100))
            .andExpect(jsonPath("$[0].exercises[0].plannedSets[0].reps").value(5));
    }

    @Test
    void completedRoutinesReturnsNotFoundForAnotherCoachsAthlete() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed-routines", this.athleteId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    @Test
    void coachCanDeleteAnAthletesLog() throws Exception
    {
        this.mockMvc.perform(delete("/api/coach/athletes/{athleteId}/completed-routines/{id}", this.athleteId, this.completedRoutineId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isNoContent());

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed-routines", this.athleteId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(jsonPath("$.length()").value(0));

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/progress/{exerciseName}", this.athleteId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deleteLogReturnsNotFoundForAnotherCoach() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(delete("/api/coach/athletes/{athleteId}/completed-routines/{id}", this.athleteId, this.completedRoutineId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed-routines", this.athleteId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(jsonPath("$.length()").value(1));
    }

    // The path names the athlete, so a log id from one of the coach's other athletes must not match
    @Test
    void deleteLogReturnsNotFoundWhenTheLogBelongsToADifferentAthlete() throws Exception
    {
        AthleteLogin otherAthlete = this.registerAndLoginAthlete(this.inviteCode);
        long otherLogId = this.readId(this.completeWorkout(otherAthlete.token(), this.routineId, this.exerciseId, PLANNED_SETS_JSON, "UTC"));

        this.mockMvc.perform(delete("/api/coach/athletes/{athleteId}/completed-routines/{id}", this.athleteId, otherLogId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isNotFound());

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/completed-routines", otherAthlete.id())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void loggedExercisesListsEachNameOnceInAlphabeticalOrder() throws Exception
    {
        long benchPressId = this.createExercise(this.coachToken, "Bench Press");
        // Bench Press comes first in the routine so alphabetical order in the response can't just be log order
        long twoExerciseRoutineId = this.createRoutine(this.coachToken, benchPressId, this.exerciseId);
        long twoExerciseScheduleId = this.createEveryDaySchedule(this.coachToken, twoExerciseRoutineId);
        String group = this.createGroup(this.coachToken, "Two Exercise Group", twoExerciseScheduleId);
        AthleteLogin athlete = this.registerAndLoginAthlete(JsonPath.read(group, "$.inviteCode"));

        // UTC-12 and UTC+14 always fall on different days, so Back Squat ends up logged twice
        this.performCompleteWorkout(athlete.token(), twoExerciseRoutineId, "-12:00",
                this.exerciseLog(benchPressId, PLANNED_SETS_JSON),
                this.exerciseLog(this.exerciseId, PLANNED_SETS_JSON))
            .andExpect(status().isCreated());
        this.completeWorkout(athlete.token(), twoExerciseRoutineId, this.exerciseId, PLANNED_SETS_JSON, "+14:00");

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/logged-exercises", athlete.id())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0]").value(EXERCISE_NAME))
            .andExpect(jsonPath("$[1]").value("Bench Press"));
    }

    @Test
    void loggedExercisesIsEmptyForAnAthleteWhoHasNotLogged() throws Exception
    {
        AthleteLogin athlete = this.registerAndLoginAthlete(this.inviteCode);

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/logged-exercises", athlete.id())
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void loggedExercisesReturnsNotFoundForAnotherCoachsAthlete() throws Exception
    {
        String otherCoachToken = this.registerAndLoginOtherCoach();

        this.mockMvc.perform(get("/api/coach/athletes/{athleteId}/logged-exercises", this.athleteId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(otherCoachToken)))
            .andExpect(status().isNotFound());
    }

    // A second athlete in the same group logging on the same day as the setUp athlete, so group tests have more than one athlete's sets to combine in one entry
    private void addSecondAthleteWorkout() throws Exception
    {
        LocalDate firstWorkoutDay = this.readFirstGroupWorkoutDay();
        this.addAthleteWorkout(this.inviteCode, "{\"weight\": 120, \"reps\": 4}", this.timeZoneOn(firstWorkoutDay));
    }

    private void addAthleteWorkout(String groupInviteCode, String setsJson, String timeZone) throws Exception
    {
        String email = this.uniqueEmail("group-athlete");
        this.registerAthlete(groupInviteCode, email);

        this.completeWorkout(this.login(email), this.routineId, this.exerciseId, setsJson, timeZone);
    }

    private void removeFromGroup(long athleteId) throws Exception
    {
        this.mockMvc.perform(delete("/api/coach/athletes/{id}/group", athleteId)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isNoContent());
    }

    private LocalDate readFirstGroupWorkoutDay() throws Exception
    {
        String response = this.mockMvc.perform(get("/api/coach/athlete-groups/{id}/progress/{exerciseName}", this.groupId, EXERCISE_NAME)
                .header(HttpHeaders.AUTHORIZATION, this.bearer(this.coachToken)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        String completedOn = JsonPath.read(response, "$[0].completedOn");
        return LocalDate.parse(completedOn);
    }

    // The server dates a workout by the current day in the request's time zone. If midnight UTC has passed since the first workout, UTC-12 is still on that day, so both workouts land in the same entry
    private String timeZoneOn(LocalDate day)
    {
        return LocalDate.now(ZoneOffset.UTC).equals(day) ? "UTC" : "-12:00";
    }
}
