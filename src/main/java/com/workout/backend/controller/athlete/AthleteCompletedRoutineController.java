package com.workout.backend.controller.athlete;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.dto.routine.CompletedRoutineResponse;
import com.workout.backend.security.AthleteOnly;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.CompletedRoutineService;

/**
 * The signed-in athlete's own workout log.
 */
@RestController
@RequestMapping("/api/athlete/completed-routines")
@AthleteOnly
public class AthleteCompletedRoutineController
{
    private final CompletedRoutineService completedRoutineService;

    public AthleteCompletedRoutineController(
        CompletedRoutineService completedRoutineService
    )
    {
        this.completedRoutineService = completedRoutineService;
    }

    @GetMapping
    public List<CompletedRoutineResponse> listCompletedRoutines(
        @CurrentUserId Long athleteId
    )
    {
        return this.completedRoutineService.getOwn(athleteId);
    }


}
