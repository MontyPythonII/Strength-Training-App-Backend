package com.workout.backend.dto.exercise;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.CompletedExerciseSet;
import com.workout.backend.model.exercises.MeasureType;

public record AthleteExerciseAveragedProgressResponse
(
    String exerciseName,
    String exerciseDescription,
    boolean barbellExercise,
    Instant completedAt,
    MeasureType measureType,
    BigDecimal averagedWeight,
    Integer averagedReps,
    Integer averagedDistance,
    Integer averagedTimeSeconds
)
{
    public static AthleteExerciseAveragedProgressResponse from(CompletedExercise exercise)
    {
        List<CompletedExerciseSet> sets = exercise.getCompletedSets();

        return new AthleteExerciseAveragedProgressResponse(
            exercise.getName(),
            exercise.getDescription(),
            exercise.isBarbellExercise(),
            exercise.getCompletedRoutine().getCompletedAt(),
            exercise.getMeasureType(),
            SetStatistics.averageWeight(sets),
            SetStatistics.averageInt(sets, CompletedExerciseSet::getReps),
            SetStatistics.averageInt(sets, CompletedExerciseSet::getDistance),
            SetStatistics.averageInt(sets, CompletedExerciseSet::getTimeSeconds)
        );
    }
}
