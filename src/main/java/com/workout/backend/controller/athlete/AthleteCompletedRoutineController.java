package com.workout.backend.controller.athlete;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.dto.exercise.CompletedExerciseResponse;
import com.workout.backend.dto.routine.CompletedRoutineResponse;
import com.workout.backend.dto.set.CompletedSetsRequest;
import com.workout.backend.security.AthleteOnly;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.CompletedRoutineService;

import jakarta.validation.Valid;

/**
 * The signed-in athlete's own workout log: reading past workouts and fixing or removing mistakes.
 */
@RestController
@RequestMapping("/api/athlete/completed-routines")
@AthleteOnly
public class AthleteCompletedRoutineController
{
    private final CompletedRoutineService completedRoutineService;

    public AthleteCompletedRoutineController(
        CompletedRoutineService completedRoutineService
    )
    {
        this.completedRoutineService = completedRoutineService;
    }

    @GetMapping
    public List<CompletedRoutineResponse> listCompletedRoutines(
        @CurrentUserId Long athleteId
    )
    {
        return this.completedRoutineService.getOwn(athleteId);
    }

    @PutMapping("/{id}/exercises/{completedExerciseId}")
    public CompletedExerciseResponse replaceSets(
        @PathVariable Long id,
        @PathVariable Long completedExerciseId,
        @RequestBody @Valid CompletedSetsRequest request,
        @CurrentUserId Long athleteId
    )
    {
        return this.completedRoutineService.replaceOwnSets(athleteId, id, completedExerciseId, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCompletedRoutine(
        @PathVariable Long id,
        @CurrentUserId Long athleteId
    )
    {
        this.completedRoutineService.deleteOwn(athleteId, id);
    }
}
