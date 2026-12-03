package com.workout.backend.dto.auth;

import java.util.Locale;

/**
 * Puts incoming emails into the one form they are stored and looked up in, so different capitalization reaches the same account.
 */
final class EmailNormalizer
{
    private EmailNormalizer()
    {
    }

    // Locale.ROOT so a server running in a locale like Turkish doesn't turn "I" into a dotless "ı"
    static String normalize(String email)
    {
        return email == null ? null : email.toLowerCase(Locale.ROOT);
    }
}
