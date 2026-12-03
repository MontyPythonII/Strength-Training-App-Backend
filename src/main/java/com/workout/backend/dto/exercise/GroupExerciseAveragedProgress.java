package com.workout.backend.dto.exercise;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.exercises.CompletedExerciseSet;
import com.workout.backend.model.exercises.MeasureType;

/**
 * One point on a group's progress chart: every set the group's athletes logged for an exercise on one calendar day, averaged together. Keyed by day rather than timestamp because athletes finish at different times.
 */
public record GroupExerciseAveragedProgress
(
    String exerciseName,
    String exerciseDescription,
    boolean barbellExercise,
    LocalDate completedOn,
    MeasureType measureType,
    BigDecimal averagedWeight,
    Integer averagedReps,
    Integer averagedDistance,
    Integer averagedTimeSeconds
)
{
    // Expects a non-empty list of the same exercise logged on the same day, so the descriptive fields are read from the first entry
    public static GroupExerciseAveragedProgress from(LocalDate completedOn, List<CompletedExercise> exercises)
    {
        CompletedExercise first = exercises.get(0);
        List<CompletedExerciseSet> sets = SetStatistics.setsOf(exercises);

        return new GroupExerciseAveragedProgress(
            first.getName(),
            first.getDescription(),
            first.isBarbellExercise(),
            completedOn,
            first.getMeasureType(),
            SetStatistics.averageWeight(sets),
            SetStatistics.averageInt(sets, CompletedExerciseSet::getReps),
            SetStatistics.averageInt(sets, CompletedExerciseSet::getDistance),
            SetStatistics.averageInt(sets, CompletedExerciseSet::getTimeSeconds)
        );
    }
}
