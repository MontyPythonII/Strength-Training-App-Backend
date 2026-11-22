package com.workout.backend.dto.exercise;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Function;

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
            averageWeight(sets),
            averageInt(sets, CompletedExerciseSet::getReps),
            averageInt(sets, CompletedExerciseSet::getDistance),
            averageInt(sets, CompletedExerciseSet::getTimeSeconds)
        );
    }

    private static BigDecimal averageWeight(List<CompletedExerciseSet> sets)
    {
        List<BigDecimal> weights = sets.stream()
            .map(CompletedExerciseSet::getWeight)
            .filter(Objects::nonNull)
            .toList();

        if (weights.isEmpty())
        {
            return null;
        }

        BigDecimal sum = weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(weights.size()), 2, RoundingMode.HALF_UP);
    }

    private static Integer averageInt(List<CompletedExerciseSet> sets, Function<CompletedExerciseSet, Integer> getter)
    {
        OptionalDouble average = sets.stream()
            .map(getter)
            .filter(Objects::nonNull)
            .mapToInt(Integer::intValue)
            .average();

        return average.isPresent() ? (int) Math.round(average.getAsDouble()) : null;
    }

}
