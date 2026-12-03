package com.workout.backend.controller.athlete;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.dto.athleteGroup.AthleteGroupResponse;
import com.workout.backend.dto.athleteGroup.JoinGroupRequest;
import com.workout.backend.security.AthleteOnly;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.AthleteGroupService;

import jakarta.validation.Valid;

/**
 * Lets a signed-in athlete join or switch to another of their coach's groups with its invite code, for example after being removed from their old group.
 */
@RestController
@RequestMapping("/api/athlete/group")
@AthleteOnly
public class AthleteGroupController
{
    private final AthleteGroupService athleteGroupService;

    public AthleteGroupController(
        AthleteGroupService athleteGroupService
    )
    {
        this.athleteGroupService = athleteGroupService;
    }

    @PostMapping("/join")
    public AthleteGroupResponse joinGroup(
        @RequestBody @Valid JoinGroupRequest request,
        @CurrentUserId Long athleteId
    )
    {
        return this.athleteGroupService.join(athleteId, request.inviteCode());
    }
}
