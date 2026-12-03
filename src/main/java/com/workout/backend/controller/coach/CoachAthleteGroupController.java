package com.workout.backend.controller.coach;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.workout.backend.dto.athleteGroup.AthleteGroupRequest;
import com.workout.backend.dto.athleteGroup.AthleteGroupResponse;
import com.workout.backend.dto.athleteGroup.GroupAttendanceResponse;
import com.workout.backend.dto.exercise.GroupExerciseAveragedProgress;
import com.workout.backend.dto.exercise.GroupExerciseMaxProgress;
import com.workout.backend.security.CoachOnly;
import com.workout.backend.security.CurrentUserId;
import com.workout.backend.service.AthleteGroupService;
import com.workout.backend.service.CompletedRoutineService;
import com.workout.backend.service.ExerciseService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/coach/athlete-groups")
@CoachOnly
public class CoachAthleteGroupController
{
    private final AthleteGroupService athleteGroupService;
    private final CompletedRoutineService completedRoutineService;
    private final ExerciseService exerciseService;

    public CoachAthleteGroupController(
        AthleteGroupService athleteGroupService,
        CompletedRoutineService completedRoutineService,
        ExerciseService exerciseService
    )
    {
        this.athleteGroupService = athleteGroupService;
        this.completedRoutineService = completedRoutineService;
        this.exerciseService = exerciseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AthleteGroupResponse createGroup(
        @RequestBody @Valid AthleteGroupRequest request,
        @CurrentUserId Long userId
    )
    {
        return this.athleteGroupService.create(userId, request);
    }

    @GetMapping("{id}")
    public AthleteGroupResponse getGroup(
        @PathVariable Long id,
        @CurrentUserId Long userId
    )
    {
        return this.athleteGroupService.get(id, userId);
    }

    @GetMapping
    public List<AthleteGroupResponse> listGroups(
        @CurrentUserId Long userId
    )
    {
        return this.athleteGroupService.get(userId);
    }

    @PostMapping("/{id}/invite-code")
    public AthleteGroupResponse regenerateInviteCode(
        @PathVariable Long id,
        @CurrentUserId Long userId
    )
    {
        return this.athleteGroupService.regenerateInviteCode(id, userId);
    }

    // date is the athlete's calendar day as YYYY-MM-DD, the same day a log is filed under
    @GetMapping("/{id}/attendance")
    public List<GroupAttendanceResponse> listAttendance(
        @PathVariable Long id,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @CurrentUserId Long userId
    )
    {
        return this.completedRoutineService.getGroupAttendance(id, date, userId);
    }

    @GetMapping("/{id}/logged-exercises")
    public List<String> listLoggedExercises(
        @PathVariable Long id,
        @CurrentUserId Long userId
    )
    {
        return this.exerciseService.getGroupLoggedExerciseNames(id, userId);
    }

    @GetMapping("/{id}/progress/{exerciseName}")
    public List<GroupExerciseAveragedProgress> listGroupExerciseAveragedProgress(
        @PathVariable Long id,
        @PathVariable String exerciseName,
        @CurrentUserId Long userId
    )
    {
        return this.exerciseService.getGroupExerciseAveragedProgressResponses(id, exerciseName, userId);
    }

    @GetMapping("/{id}/progress/{exerciseName}/max")
    public List<GroupExerciseMaxProgress> listGroupExerciseMaxProgress(
        @PathVariable Long id,
        @PathVariable String exerciseName,
        @CurrentUserId Long userId
    )
    {
        return this.exerciseService.getGroupExerciseMaxProgressResponses(id, exerciseName, userId);
    }

    @PutMapping("/{id}")
    public AthleteGroupResponse updateGroup(
        @PathVariable Long id,
        @RequestBody @Valid AthleteGroupRequest request,
        @CurrentUserId Long userId
    )
    {
        return this.athleteGroupService.update(id, userId, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGroup(
        @PathVariable Long id,
        @CurrentUserId Long userId
    )
    {
        this.athleteGroupService.delete(id, userId);
    }
}
