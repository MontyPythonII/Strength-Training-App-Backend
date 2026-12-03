package com.workout.backend.dto.exercise;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Function;

import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.CompletedExerciseSet;

/**
 * Set math shared by the progress responses so the averaged and max versions treat missing values and rounding the same way. Each field is reduced on its own, so a max response can pair the heaviest weight with the highest reps even if they came from different sets.
 */
final class SetStatistics
{
    private SetStatistics() {}

    // Pools every set from several logged exercises so a group is reduced as if it were one big workout
    static List<CompletedExerciseSet> setsOf(List<CompletedExercise> exercises)
    {
        return exercises.stream()
            .flatMap(exercise -> exercise.getCompletedSets().stream())
            .toList();
    }

    static BigDecimal averageWeight(List<CompletedExerciseSet> sets)
    {
        List<BigDecimal> weights = weights(sets);

        if (weights.isEmpty())
        {
            return null;
        }

        BigDecimal sum = weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(weights.size()), 2, RoundingMode.HALF_UP);
    }

    static Integer averageInt(List<CompletedExerciseSet> sets, Function<CompletedExerciseSet, Integer> getter)
    {
        OptionalDouble average = sets.stream()
            .map(getter)
            .filter(Objects::nonNull)
            .mapToInt(Integer::intValue)
            .average();

        return average.isPresent() ? (int) Math.round(average.getAsDouble()) : null;
    }

    static BigDecimal maxWeight(List<CompletedExerciseSet> sets)
    {
        return weights(sets).stream()
            .max(Comparator.naturalOrder())
            .orElse(null);
    }

    static Integer maxInt(List<CompletedExerciseSet> sets, Function<CompletedExerciseSet, Integer> getter)
    {
        return sets.stream()
            .map(getter)
            .filter(Objects::nonNull)
            .max(Comparator.naturalOrder())
            .orElse(null);
    }

    private static List<BigDecimal> weights(List<CompletedExerciseSet> sets)
    {
        return sets.stream()
            .map(CompletedExerciseSet::getWeight)
            .filter(Objects::nonNull)
            .toList();
    }
}
