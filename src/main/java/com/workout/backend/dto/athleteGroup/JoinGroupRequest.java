package com.workout.backend.dto.athleteGroup;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record JoinGroupRequest
(
    @NotNull UUID inviteCode
)
{}
