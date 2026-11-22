package com.workout.backend.service.exceptions;

/**
 * A coach tried to create or rename an exercise to a name they already use.
 */
public class DuplicateExerciseNameException extends RuntimeException
{
    public DuplicateExerciseNameException(String name)
    {
        super("You already have an exercise named: " + name);
    }
}
