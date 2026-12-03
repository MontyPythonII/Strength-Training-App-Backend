package com.workout.backend.controller.athlete;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.dto.exercise.AthleteExerciseAveragedProgressResponse;
import com.workout.backend.dto.exercise.AthleteExerciseMaxProgressResponse;
import com.workout.backend.dto.exercise.CompletedExerciseResponse;
import com.workout.backend.security.AthleteOnly;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.ExerciseService;

/**
 * The signed-in athlete's own progress, matching what their coach sees for them under /api/coach/athletes/{athleteId}.
 */
@RestController
@RequestMapping("/api/athlete")
@AthleteOnly
public class AthleteProgressController
{
    private final ExerciseService exerciseService;

    public AthleteProgressController(
        ExerciseService exerciseService
    )
    {
        this.exerciseService = exerciseService;
    }

    @GetMapping("/logged-exercises")
    public List<String> listLoggedExercises(
        @CurrentUserId Long athleteId
    )
    {
        return this.exerciseService.getOwnLoggedExerciseNames(athleteId);
    }

    @GetMapping("/progress/{exerciseName}")
    public List<AthleteExerciseAveragedProgressResponse> listExerciseAveragedProgress(
        @PathVariable String exerciseName,
        @CurrentUserId Long athleteId
    )
    {
        return this.exerciseService.getOwnExerciseAveragedProgressResponses(athleteId, exerciseName);
    }

    @GetMapping("/progress/{exerciseName}/max")
    public List<AthleteExerciseMaxProgressResponse> listExerciseMaxProgress(
        @PathVariable String exerciseName,
        @CurrentUserId Long athleteId
    )
    {
        return this.exerciseService.getOwnExerciseMaxProgressResponses(athleteId, exerciseName);
    }

    @GetMapping("/completed/{exerciseName}")
    public List<CompletedExerciseResponse> listCompletedExercises(
        @PathVariable String exerciseName,
        @CurrentUserId Long athleteId
    )
    {
        return this.exerciseService.getOwnCompletedExerciseResponses(athleteId, exerciseName);
    }
}
