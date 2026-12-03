package com.workout.backend.controller.coach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneOffset;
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

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.TestcontainersConfiguration;

/**
 * Integration tests for the coach athlete endpoints: listing athletes, listing a group's athletes and reading an athlete's or a group's exercise progress. Data is built through the real API so each test covers the whole flow from sign-up to the response.
 */
@SpringBootTest(properties = "app.jwt.secret=test-secret-that-is-at-least-32-bytes-long")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CoachAthleteControllerTests
{
    private static final String PASSWORD = "password123";
    private static final String EXERCISE_NAME = "Back Squat";

    @Autowired
    private MockMvc mockMvc;

    private String coachToken;
    private String athleteToken;
    private String athleteEmail;
    private long athleteId;
    private long groupId;
    private String inviteCode;
    private long routineId;
    private long exerciseId;
    private long scheduleId;

    // Every test gets its own coach and athlete so tests never see each other's rows in the shared container
    @BeforeEach
    void setUp() throws Exception
    {
        String coachEmail = this.uniqueEmail("coach");
        this.registerCoach(coachEmail);
        this.coachToken = this.login(coachEmail);

        this.exerciseId = this.createExercise(this.coachToken, EXERCISE_NAME);
        this.routineId = this.createRoutine(this.coachToken, this.exerciseId);
        this.scheduleId = this.createEveryDaySchedule(this.coachToken, this.routineId);
        String group = this.createGroup(this.coachToken, "Test Group", this.scheduleId);
        this.groupId = this.readId(group);
        this.inviteCode = JsonPath.read(group, "$.inviteCode");

        this.athleteEmail = this.uniqueEmail("athlete");
        this.athleteId = this.registerAthlete(this.inviteCode, this.athleteEmail);
        this.athleteToken = this.login(this.athleteEmail);

        this.completeWorkout(this.athleteToken, this.routineId, this.exerciseId, "{\"weight\": 100, \"reps\": 5}, {\"weight\": 110, \"reps\": 3}", "UTC");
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

    private void registerCoach(String email) throws Exception
    {
        String body = """
            {"email": "%s", "displayName": "Test Coach", "password": "%s"}
            """.formatted(email, PASSWORD);

        this.postJson("/api/auth/coach/register", null, body);
    }

    private long registerAthlete(String inviteCode, String email) throws Exception
    {
        String body = """
            {"inviteCode": "%s", "email": "%s", "displayName": "Test Athlete", "password": "%s"}
            """.formatted(inviteCode, email, PASSWORD);

        return this.readId(this.postJson("/api/auth/athlete/register", null, body));
    }

    private String login(String email) throws Exception
    {
        String body = """
            {"email": "%s", "password": "%s"}
            """.formatted(email, PASSWORD);

        String response = this.mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return JsonPath.read(response, "$.accessToken");
    }

    private long createExercise(String token, String name) throws Exception
    {
        String body = """
            {
                "name": "%s",
                "description": "Test exercise",
                "barbellExercise": true,
                "measureType": "REPS",
                "sets": [{"weight": 100, "reps": 5}]
            }
            """.formatted(name);

        return this.readId(this.postJson("/api/coach/exercises", token, body));
    }

    private long createRoutine(String token, long exerciseId) throws Exception
    {
        String body = """
            {"name": "Leg Day", "description": "Test routine", "exerciseIds": [%d]}
            """.formatted(exerciseId);

        return this.readId(this.postJson("/api/coach/routines", token, body));
    }

    // Same routine on every day so completing it works no matter which day the test runs
    private long createEveryDaySchedule(String token, long routineId) throws Exception
    {
        String body = """
            {
                "name": "Every Day",
                "description": "Test schedule",
                "routineIdsByDay": {
                    "MONDAY": %1$d, "TUESDAY": %1$d, "WEDNESDAY": %1$d, "THURSDAY": %1$d,
                    "FRIDAY": %1$d, "SATURDAY": %1$d, "SUNDAY": %1$d
                }
            }
            """.formatted(routineId);

        return this.readId(this.postJson("/api/coach/schedules", token, body));
    }

    // Returns the raw group JSON because callers need both the id and the invite code
    private String createGroup(String token, String name, Long scheduleId) throws Exception
    {
        String body = """
            {"name": "%s", "description": "Test group", "scheduleId": %s}
            """.formatted(name, scheduleId);

        return this.postJson("/api/coach/athlete-groups", token, body);
    }

    private String registerAndLoginOtherCoach() throws Exception
    {
        String email = this.uniqueEmail("other-coach");
        this.registerCoach(email);
        return this.login(email);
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

    // setsJson is the inside of the completedSets array, so each test can log whatever weights it needs
    private void completeWorkout(String token, long routineId, long exerciseId, String setsJson, String timeZone) throws Exception
    {
        String body = """
            {
                "routineId": %d,
                "completedExercises": [
                    {
                        "exerciseId": %d,
                        "completedSets": [%s]
                    }
                ]
            }
            """.formatted(routineId, exerciseId, setsJson);

        this.mockMvc.perform(post("/api/athlete/routines/complete")
                .header(HttpHeaders.AUTHORIZATION, this.bearer(token))
                .header("X-Time-Zone", timeZone)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated());
    }

    private String postJson(String url, String token, String body) throws Exception
    {
        var request = post(url)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body);

        if (token != null)
        {
            request.header(HttpHeaders.AUTHORIZATION, this.bearer(token));
        }

        return this.mockMvc.perform(request)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    }

    private long readId(String json)
    {
        Number id = JsonPath.read(json, "$.id");
        return id.longValue();
    }

    private String bearer(String token)
    {
        return "Bearer " + token;
    }

    private String uniqueEmail(String prefix)
    {
        return prefix + "-" + UUID.randomUUID() + "@test.com";
    }
}
