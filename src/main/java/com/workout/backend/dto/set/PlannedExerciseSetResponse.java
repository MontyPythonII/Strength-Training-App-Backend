package com.workout.backend.dto.set;

import java.math.BigDecimal;

import com.workout.backend.model.exercises.PlannedExerciseSet;

public record PlannedExerciseSetResponse
(
    int setNumber,
    BigDecimal weight,
    Integer reps,
    Integer distance,
    Integer timeSeconds
)
{
    public static PlannedExerciseSetResponse from(PlannedExerciseSet set)
    {
        return new PlannedExerciseSetResponse(
            set.getSetNumber(),
            set.getWeight(),
            set.getReps(),
            set.getDistance(),
            set.getTimeSeconds()
        );
    }
}
