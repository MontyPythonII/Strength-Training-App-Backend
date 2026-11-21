package com.workout.backend.controller.coach;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.security.CoachOnly;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.AthleteGroupService;

@RestController
@RequestMapping("/api/coach/athletes")
@CoachOnly
public class CoachAthleteController
{
    private final AthleteGroupService athleteGroupService;

    public CoachAthleteController(
        AthleteGroupService athleteGroupService
    )
    {
        this.athleteGroupService = athleteGroupService;
    }

    @DeleteMapping("/{id}/group")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFromGroup(
        @PathVariable Long id,
        @CurrentUserId Long userId
    )
    {
        this.athleteGroupService.removeAthlete(id, userId);
    }
}
