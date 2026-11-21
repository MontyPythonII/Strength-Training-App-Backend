package com.workout.backend.service.exceptions;

import java.util.Collection;

/**
 * Thrown when a coach deletes something other data still points to, so the coach unlinks it first instead of athletes silently losing part of their plan.
 */
public class ModelInUseException extends RuntimeException
{
    public ModelInUseException(Class<?> modelType, Long id, String usedByLabel, Collection<String> usedByNames)
    {
        super(modelType.getSimpleName() + " " + id + " is still used by " + usedByLabel + ": " + String.join(", ", usedByNames));
    }
}
