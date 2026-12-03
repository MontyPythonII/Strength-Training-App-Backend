package com.workout.backend.dto.athleteGroup;

import com.workout.backend.dto.routine.CompletedRoutineResponse;
import com.workout.backend.model.routines.CompletedRoutine;
import com.workout.backend.model.users.User;

// One row per athlete in the group. completedRoutine is null when they didn't log anything that day
public record GroupAttendanceResponse
(
    Long athleteId,
    String displayName,
    CompletedRoutineResponse completedRoutine
)
{
    public static GroupAttendanceResponse from(User athlete, CompletedRoutine completedRoutine)
    {
        return new GroupAttendanceResponse(
            athlete.getId(),
            athlete.getDisplayName(),
            completedRoutine == null ? null : CompletedRoutineResponse.from(completedRoutine)
        );
    }
}
