package com.workout.backend.dto.exercise;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.CompletedExerciseSet;
import com.workout.backend.model.exercises.MeasureType;

/**
 * One point on a group's progress chart: the best value any athlete in the group logged for an exercise on one calendar day.
 */
public record GroupExerciseMaxProgress
(
    String exerciseName,
    String exerciseDescription,
    boolean barbellExercise,
    LocalDate completedOn,
    MeasureType measureType,
    BigDecimal maxWeight,
    Integer maxReps,
    Integer maxDistance,
    Integer maxTimeSeconds
)
{
    // Expects a non-empty list of the same exercise logged on the same day, so the descriptive fields are read from the first entry
    public static GroupExerciseMaxProgress from(LocalDate completedOn, List<CompletedExercise> exercises)
    {
        CompletedExercise first = exercises.get(0);
        List<CompletedExerciseSet> sets = SetStatistics.setsOf(exercises);

        return new GroupExerciseMaxProgress(
            first.getName(),
            first.getDescription(),
            first.isBarbellExercise(),
            completedOn,
            first.getMeasureType(),
            SetStatistics.maxWeight(sets),
            SetStatistics.maxInt(sets, CompletedExerciseSet::getReps),
            SetStatistics.maxInt(sets, CompletedExerciseSet::getDistance),
            SetStatistics.maxInt(sets, CompletedExerciseSet::getTimeSeconds)
        );
    }
}
