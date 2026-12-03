package com.workout.backend.controller.coach;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.dto.athlete.AthleteResponse;
import com.workout.backend.dto.exercise.AthleteExerciseAveragedProgressResponse;
import com.workout.backend.dto.exercise.AthleteExerciseMaxProgressResponse;
import com.workout.backend.dto.exercise.CompletedExerciseResponse;
import com.workout.backend.dto.routine.CompletedRoutineResponse;
import com.workout.backend.security.CoachOnly;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.AthleteGroupService;
import com.workout.backend.service.CompletedRoutineService;
import com.workout.backend.service.ExerciseService;
import com.workout.backend.service.UserService;

@RestController
@RequestMapping("/api/coach/athletes")
@CoachOnly
public class CoachAthleteController
{
    private final AthleteGroupService athleteGroupService;
    private final CompletedRoutineService completedRoutineService;
    private final ExerciseService exerciseService;
    private final UserService userService;

    public CoachAthleteController(
        AthleteGroupService athleteGroupService,
        CompletedRoutineService completedRoutineService,
        ExerciseService exerciseService,
        UserService userService
    )
    {
        this.athleteGroupService = athleteGroupService;
        this.completedRoutineService = completedRoutineService;
        this.exerciseService = exerciseService;
        this.userService = userService;
    }

    @PutMapping("/{id}/group/{groupId}")
    public AthleteResponse assignToGroup(
        @PathVariable Long id,
        @PathVariable Long groupId,
        @CurrentUserId Long userId
    )
    {
        return this.athleteGroupService.assignAthlete(id, groupId, userId);
    }

    @DeleteMapping("/{id}/group")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFromGroup(
        @PathVariable Long id,
        @CurrentUserId Long userId
    )
    {
        this.athleteGroupService.removeAthlete(id, userId);
    }

    @GetMapping
    public List<AthleteResponse> listAthletes(
        @CurrentUserId Long userId
    )
    {
        return this.userService.getAthleteResponses(userId);
    }

    @GetMapping("/{groupId}")
    public List<AthleteResponse> listAthletesFromGroup(
        @PathVariable Long groupId,
        @CurrentUserId Long userId
    )
    {
        return this.userService.getAthleteResponses(userId, groupId);
    }

    @GetMapping("/{athleteId}/progress/{exerciseName}")
    public List<AthleteExerciseAveragedProgressResponse> listAthleteExerciseAveragedProgress(
        @PathVariable Long athleteId,
        @PathVariable String exerciseName,
        @CurrentUserId Long userId
    )
    {
        return this.exerciseService.getAthleteExerciseAveragedProgressResponses(athleteId, exerciseName, userId);
    }

    @GetMapping("/{athleteId}/progress/{exerciseName}/max")
    public List<AthleteExerciseMaxProgressResponse> listAthleteExerciseMaxProgress(
        @PathVariable Long athleteId,
        @PathVariable String exerciseName,
        @CurrentUserId Long userId
    )
    {
        return this.exerciseService.getAthleteExerciseMaxProgressResponses(athleteId, exerciseName, userId);
    }

    @GetMapping("/{athleteId}/completed/{exerciseName}")
    public List<CompletedExerciseResponse> listCompletedExerciseResponses(
        @PathVariable Long athleteId,
        @PathVariable String exerciseName,
        @CurrentUserId Long userId
    )
    {
        return this.exerciseService.getCompletedExerciseResponses(athleteId, exerciseName, userId);
    }

    @GetMapping("/{athleteId}/logged-exercises")
    public List<String> listLoggedExercises(
        @PathVariable Long athleteId,
        @CurrentUserId Long userId
    )
    {
        return this.exerciseService.getLoggedExerciseNames(athleteId, userId);
    }

    @GetMapping("/{athleteId}/completed-routines")
    public List<CompletedRoutineResponse> listCompletedRoutines(
        @PathVariable Long athleteId,
        @CurrentUserId Long userId
    )
    {
        return this.completedRoutineService.getForCoach(athleteId, userId);
    }

    @DeleteMapping("/{athleteId}/completed-routines/{completedRoutineId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCompletedRoutine(
        @PathVariable Long athleteId,
        @PathVariable Long completedRoutineId,
        @CurrentUserId Long userId
    )
    {
        this.completedRoutineService.deleteForCoach(athleteId, completedRoutineId, userId);
    }
}
