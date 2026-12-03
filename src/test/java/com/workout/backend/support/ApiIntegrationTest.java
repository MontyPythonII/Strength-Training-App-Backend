package com.workout.backend.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.workout.backend.TestcontainersConfiguration;

/**
 * Base for integration tests that drive the real API through MockMvc against a Testcontainers Postgres. Every helper goes through the HTTP endpoints, so test data is built the same way a client would build it. Each test creates its own users with unique emails, so tests never see each other's rows in the shared container.
 */
@SpringBootTest(properties = "app.jwt.secret=test-secret-that-is-at-least-32-bytes-long")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class ApiIntegrationTest
{
    protected static final String PASSWORD = "password123";
    protected static final String EXERCISE_NAME = "Back Squat";

    // The sets createExercise plans for EXERCISE_NAME. Also used as a plain log when the numbers don't matter
    protected static final String PLANNED_SETS_JSON = "{\"weight\": 100, \"reps\": 5}";

    @Autowired
    protected MockMvc mockMvc;

    // A coach whose one exercise sits in a routine scheduled every day, with a group running that schedule. That's the least an athlete needs before they can log
    public record CoachSetup(String token, long exerciseId, long routineId, long scheduleId, long groupId, String inviteCode) {}

    public record AthleteLogin(long id, String email, String token) {}

    protected CoachSetup createCoachWithGroup() throws Exception
    {
        String email = this.uniqueEmail("coach");
        this.registerCoach(email);
        String token = this.login(email);

        long exerciseId = this.createExercise(token, EXERCISE_NAME);
        long routineId = this.createRoutine(token, exerciseId);
        long scheduleId = this.createEveryDaySchedule(token, routineId);
        String group = this.createGroup(token, "Test Group", scheduleId);

        return new CoachSetup(token, exerciseId, routineId, scheduleId, this.readId(group), JsonPath.read(group, "$.inviteCode"));
    }

    protected AthleteLogin registerAndLoginAthlete(String inviteCode) throws Exception
    {
        String email = this.uniqueEmail("athlete");
        long id = this.registerAthlete(inviteCode, email);

        return new AthleteLogin(id, email, this.login(email));
    }

    protected String registerAndLoginOtherCoach() throws Exception
    {
        String email = this.uniqueEmail("other-coach");
        this.registerCoach(email);
        return this.login(email);
    }

    protected void registerCoach(String email) throws Exception
    {
        String body = """
            {"email": "%s", "displayName": "Test Coach", "password": "%s"}
            """.formatted(email, PASSWORD);

        this.postJson("/api/auth/coach/register", null, body);
    }

    protected long registerAthlete(String inviteCode, String email) throws Exception
    {
        return this.registerAthlete(inviteCode, email, "Test Athlete");
    }

    protected long registerAthlete(String inviteCode, String email, String displayName) throws Exception
    {
        String body = """
            {"inviteCode": "%s", "email": "%s", "displayName": "%s", "password": "%s"}
            """.formatted(inviteCode, email, displayName, PASSWORD);

        return this.readId(this.postJson("/api/auth/athlete/register", null, body));
    }

    protected String login(String email) throws Exception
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

    protected long createExercise(String token, String name) throws Exception
    {
        String body = """
            {
                "name": "%s",
                "description": "Test exercise",
                "barbellExercise": true,
                "measureType": "REPS",
                "sets": [%s]
            }
            """.formatted(name, PLANNED_SETS_JSON);

        return this.readId(this.postJson("/api/coach/exercises", token, body));
    }

    protected long createRoutine(String token, long... exerciseIds) throws Exception
    {
        String ids = Arrays.stream(exerciseIds)
            .mapToObj(String::valueOf)
            .collect(Collectors.joining(", "));

        String body = """
            {"name": "Leg Day", "description": "Test routine", "exerciseIds": [%s]}
            """.formatted(ids);

        return this.readId(this.postJson("/api/coach/routines", token, body));
    }

    // Same routine on every day so logging works no matter which day the test runs
    protected long createEveryDaySchedule(String token, long routineId) throws Exception
    {
        return this.readId(this.postJson("/api/coach/schedules", token, this.everyDayScheduleJson(routineId, null, null)));
    }

    protected String everyDayScheduleJson(long routineId, LocalDate startDate, LocalDate endDate)
    {
        return """
            {
                "name": "Every Day",
                "description": "Test schedule",
                "routineIdsByDay": {
                    "MONDAY": %1$d, "TUESDAY": %1$d, "WEDNESDAY": %1$d, "THURSDAY": %1$d,
                    "FRIDAY": %1$d, "SATURDAY": %1$d, "SUNDAY": %1$d
                },
                "startDate": %2$s,
                "endDate": %3$s
            }
            """.formatted(routineId, this.jsonDate(startDate), this.jsonDate(endDate));
    }

    // Returns the raw group JSON because callers often need both the id and the invite code
    protected String createGroup(String token, String name, Long scheduleId) throws Exception
    {
        String body = """
            {"name": "%s", "description": "Test group", "scheduleId": %s}
            """.formatted(name, scheduleId);

        return this.postJson("/api/coach/athlete-groups", token, body);
    }

    // setsJson is the inside of the completedSets array, so each test can log whatever weights it needs. Returns the logged workout's JSON
    protected String completeWorkout(String token, long routineId, long exerciseId, String setsJson, String timeZone) throws Exception
    {
        return this.performCompleteWorkout(token, routineId, exerciseId, setsJson, timeZone)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    }

    protected ResultActions performCompleteWorkout(String token, long routineId, long exerciseId, String setsJson, String timeZone) throws Exception
    {
        return this.performCompleteWorkout(token, routineId, timeZone, this.exerciseLog(exerciseId, setsJson));
    }

    // For workouts with several exercises. Build each entry with exerciseLog
    protected ResultActions performCompleteWorkout(String token, long routineId, String timeZone, String... exerciseLogs) throws Exception
    {
        String body = """
            {"routineId": %d, "completedExercises": [%s]}
            """.formatted(routineId, String.join(", ", exerciseLogs));

        return this.mockMvc.perform(post("/api/athlete/routines/complete")
            .header(HttpHeaders.AUTHORIZATION, this.bearer(token))
            .header("X-Time-Zone", timeZone)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    protected String exerciseLog(long exerciseId, String setsJson)
    {
        return """
            {"exerciseId": %d, "completedSets": [%s]}
            """.formatted(exerciseId, setsJson);
    }

    protected String postJson(String url, String token, String body) throws Exception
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

    protected long readId(String json)
    {
        return this.readLong(json, "$.id");
    }

    protected long readLong(String json, String path)
    {
        Number value = JsonPath.read(json, path);
        return value.longValue();
    }

    protected String bearer(String token)
    {
        return "Bearer " + token;
    }

    protected String uniqueEmail(String prefix)
    {
        return prefix + "-" + UUID.randomUUID() + "@test.com";
    }

    private String jsonDate(LocalDate date)
    {
        return date == null ? "null" : "\"" + date + "\"";
    }
}
