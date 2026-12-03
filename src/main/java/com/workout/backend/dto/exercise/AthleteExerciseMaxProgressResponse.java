package com.workout.backend.dto.exercise;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.CompletedExerciseSet;
import com.workout.backend.model.exercises.MeasureType;

/**
 * One point on an athlete's progress chart: the best value from each field across the sets of one logged exercise.
 */
public record AthleteExerciseMaxProgressResponse
(
    String exerciseName,
    String exerciseDescription,
    boolean barbellExercise,
    Instant completedAt,
    MeasureType measureType,
    BigDecimal maxWeight,
    Integer maxReps,
    Integer maxDistance,
    Integer maxTimeSeconds
)
{
    public static AthleteExerciseMaxProgressResponse from(CompletedExercise exercise)
    {
        List<CompletedExerciseSet> sets = exercise.getCompletedSets();

        return new AthleteExerciseMaxProgressResponse(
            exercise.getName(),
            exercise.getDescription(),
            exercise.isBarbellExercise(),
            exercise.getCompletedRoutine().getCompletedAt(),
            exercise.getMeasureType(),
            SetStatistics.maxWeight(sets),
            SetStatistics.maxInt(sets, CompletedExerciseSet::getReps),
            SetStatistics.maxInt(sets, CompletedExerciseSet::getDistance),
            SetStatistics.maxInt(sets, CompletedExerciseSet::getTimeSeconds)
        );
    }
}
