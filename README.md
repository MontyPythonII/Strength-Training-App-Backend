# Workout App Backend

REST API for a coaching app. Coaches build exercises, routines and weekly schedules, then assign them to groups of athletes. Athletes join a group with an invite code, see what's scheduled for the day and log their sets. Coaches can then look back at each athlete's history and progress.

Built with Java 25, Spring Boot 4, PostgreSQL and Flyway. Auth is stateless JWT.

## Running locally

You need JDK 25 and Docker.

```bash
cp .env.example .env    # then fill in JWT_SECRET and POSTGRES_PASSWORD
set -a; source .env; set +a
./mvnw spring-boot:run
```

Spring starts the Postgres container from `compose.yaml` on its own, and Flyway runs the migrations on startup. The API is on `http://localhost:8081`.

`JWT_SECRET` has to be at least 32 characters or the app won't start. `openssl rand -base64 48` works.

If the frontend runs on a different origin than the API, set `CORS_ALLOWED_ORIGINS` to a comma-separated list like `http://localhost:5173`. Left empty, browsers on other origins are refused.

## Production

```bash
docker compose -f compose.prod.yaml up -d --build
```

This builds the image and runs it next to its own Postgres. The port is bound to `127.0.0.1:8081`, so put a reverse proxy in front of it.

## Tests

```bash
./mvnw test -Dtest='*Tests,!WorkoutBackendApplicationTests'
```

Most of these are integration tests that run against a real Postgres through Testcontainers, so Docker has to be running. `WorkoutBackendApplicationTests` is left out because it starts without a JWT secret and fails.

## Endpoints

Everything except register and login needs an `Authorization: Bearer <token>` header. Coach routes need a coach token and athlete routes need an athlete token.

**Auth** (`/api/auth`)

| Method | Path | |
|---|---|---|
| POST | `/coach/register` | |
| POST | `/athlete/register` | needs a group invite code |
| POST | `/login` | returns the token |
| GET | `/me` | current user |
| PUT | `/me/password` | needs the current password. Tokens already issued stay valid until they expire |

**Coach** (`/api/coach`)

| Method | Path | |
|---|---|---|
| GET, POST | `/exercises` | names are unique per coach |
| GET, PUT, DELETE | `/exercises/{id}` | |
| GET, POST | `/routines` | |
| GET, PUT, DELETE | `/routines/{id}` | |
| GET, POST | `/schedules` | maps days of the week to routines, with optional inclusive `startDate` and `endDate` |
| GET, PUT, DELETE | `/schedules/{id}` | |
| GET, POST | `/athlete-groups` | |
| GET, PUT, DELETE | `/athlete-groups/{id}` | |
| POST | `/athlete-groups/{id}/invite-code` | replace the invite code, the old one stops working |
| GET | `/athlete-groups/{id}/attendance?date=YYYY-MM-DD` | every member with their workout that day, or `null` |
| GET | `/athlete-groups/{id}/logged-exercises` | exercise names the group's members have logged |
| GET | `/athlete-groups/{id}/progress/{exerciseName}` | all members' sets averaged per day |
| GET | `/athlete-groups/{id}/progress/{exerciseName}/max` | best value per day across members |
| GET | `/athletes` | all of your athletes |
| GET | `/athletes/{groupId}` | athletes in one group |
| PUT | `/athletes/{id}/group/{groupId}` | put an athlete in one of your groups, moving them if needed |
| DELETE | `/athletes/{id}/group` | remove an athlete from their group |
| GET | `/athletes/{athleteId}/logged-exercises` | exercise names they have logged |
| GET | `/athletes/{athleteId}/progress/{exerciseName}` | averaged weight/reps per session |
| GET | `/athletes/{athleteId}/progress/{exerciseName}/max` | best weight/reps per session |
| GET | `/athletes/{athleteId}/completed/{exerciseName}` | every logged set, with what was planned |
| GET | `/athletes/{athleteId}/completed-routines` | their workouts, newest first |
| DELETE | `/athletes/{athleteId}/completed-routines/{id}` | remove a bad log |

**Athlete** (`/api/athlete`)

| Method | Path | |
|---|---|---|
| GET | `/schedule` | the group's active schedule |
| GET | `/routines` | |
| GET | `/routines/{day}` | |
| POST | `/routines/complete` | log today's workout, needs an `X-Time-Zone` header like `America/Chicago` |
| GET | `/completed-routines` | your workouts, newest first |
| PUT | `/completed-routines/{id}/exercises/{exerciseId}` | replace the sets logged for one exercise |
| DELETE | `/completed-routines/{id}` | |
| GET | `/logged-exercises` | |
| GET | `/progress/{exerciseName}` | |
| GET | `/progress/{exerciseName}/max` | |
| GET | `/completed/{exerciseName}` | |
| POST | `/group/join` | join another of your coach's groups with its invite code |

An athlete can only log one workout per day, and only while the schedule's dates include that day. Deleting a log frees the day up again. Each logged exercise keeps a copy of the sets the coach planned at the time, under `plannedSets`. Workouts logged before that was added have none.
