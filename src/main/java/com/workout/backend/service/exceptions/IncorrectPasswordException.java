package com.workout.backend.service.exceptions;

/**
 * Raised when a signed-in user changes their password but gets the current one wrong. Kept apart from bad login credentials so the client doesn't treat it as an expired session.
 */
public class IncorrectPasswordException extends RuntimeException
{
    public IncorrectPasswordException()
    {
        super("Current password is incorrect");
    }
}
