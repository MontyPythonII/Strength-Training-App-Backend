package com.workout.backend.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// The new password has the same limits as sign-up
public record ChangePasswordRequest
(
    @NotBlank String currentPassword,
    @NotBlank @Size(min = 8, max = 128) String newPassword
)
{}
