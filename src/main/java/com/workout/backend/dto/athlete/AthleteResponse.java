package com.workout.backend.dto.athlete;

import com.workout.backend.dto.athleteGroup.AthleteGroupResponse;
import com.workout.backend.model.groups.AthleteGroup;
import com.workout.backend.model.users.User;

public record AthleteResponse
(
    Long id,
    String displayName,
    String email,
    AthleteGroupResponse athleteGroup
)
{
    public static AthleteResponse from(User athlete)
    {
        AthleteGroup group = athlete.getAthleteGroup();

        return new AthleteResponse(
            athlete.getId(),
            athlete.getDisplayName(),
            athlete.getEmail(),
            group == null ? null : AthleteGroupResponse.from(group)
        );
    }
}
