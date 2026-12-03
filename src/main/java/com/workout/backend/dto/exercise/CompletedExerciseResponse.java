package com.workout.backend.dto.exercise;

import java.util.List;

import com.workout.backend.dto.set.CompletedExerciseSetResponse;
import com.workout.backend.dto.set.PlannedExerciseSetResponse;
import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.MeasureType;

// plannedSets is what the coach had planned when this was logged, so clients can show planned vs actual. It's empty for workouts logged before plans were recorded
public record CompletedExerciseResponse
(
    Long id,
    String name,
    String description,
    boolean barbellExercise,
    MeasureType measureType,
    List<CompletedExerciseSetResponse> sets,
    List<PlannedExerciseSetResponse> plannedSets
)
{
    public static CompletedExerciseResponse from(CompletedExercise exercise)
    {
        List<CompletedExerciseSetResponse> sets = exercise.getCompletedSets()
            .stream()
            .map(CompletedExerciseSetResponse::from)
            .toList();

        List<PlannedExerciseSetResponse> plannedSets = exercise.getPlannedSets()
            .stream()
            .map(PlannedExerciseSetResponse::from)
            .toList();

        return new CompletedExerciseResponse(
            exercise.getId(),
            exercise.getName(),
            exercise.getDescription(),
            exercise.isBarbellExercise(),
            exercise.getMeasureType(),
            sets,
            plannedSets
        );
    }
}
