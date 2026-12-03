package com.workout.backend.dto.set;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

// The full corrected list of sets for one logged exercise. It replaces what was there, and set numbers come from the order sent
public record CompletedSetsRequest
(
    @NotEmpty List<@NotNull @Valid CompletedExerciseSetRequest> completedSets
)
{}
