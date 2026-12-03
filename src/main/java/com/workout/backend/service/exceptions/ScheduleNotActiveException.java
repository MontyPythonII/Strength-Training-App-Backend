package com.workout.backend.service.exceptions;

import java.time.LocalDate;

/**
 * Raised when an athlete logs a workout on a day outside their group's schedule dates, either before it starts or after it ends.
 */
public class ScheduleNotActiveException extends RuntimeException
{
    public ScheduleNotActiveException(LocalDate day)
    {
        super("Your group's schedule is not running on " + day);
    }
}
