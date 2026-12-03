package com.workout.backend.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.workout.backend.dto.athleteGroup.GroupAttendanceResponse;
import com.workout.backend.dto.exercise.CompletedExerciseResponse;
import com.workout.backend.dto.routine.CompletedRoutineResponse;
import com.workout.backend.dto.set.CompletedExerciseSetRequest;
import com.workout.backend.dto.set.CompletedSetsRequest;
import com.workout.backend.model.exercises.CompletedExercise;
import com.workout.backend.model.groups.AthleteGroup;
import com.workout.backend.model.routines.CompletedRoutine;
import com.workout.backend.model.users.User;
import com.workout.backend.repository.AthleteGroupRepository;
import com.workout.backend.repository.CompletedRoutineRepository;
import com.workout.backend.repository.UserRepository;
import com.workout.backend.service.exceptions.ModelNotFoundException;

/**
 * Reading and correcting workouts after they've been logged. Logging itself stays in RoutineService because it depends on the schedule, while everything here only needs the log.
 */
@Service
public class CompletedRoutineService
{
    private final CompletedRoutineRepository completedRoutineRepository;
    private final AthleteGroupRepository athleteGroupRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    public CompletedRoutineService(
        CompletedRoutineRepository completedRoutineRepository,
        AthleteGroupRepository athleteGroupRepository,
        UserRepository userRepository,
        UserService userService
    )
    {
        this.completedRoutineRepository = completedRoutineRepository;
        this.athleteGroupRepository = athleteGroupRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<CompletedRoutineResponse> getOwn(
        Long athleteId
    )
    {
        return this.completedRoutineRepository.findByAthleteIdOrderByCompletedOnDesc(athleteId)
            .stream()
            .map(CompletedRoutineResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CompletedRoutineResponse> getForCoach(
        Long athleteId,
        Long coachId
    )
    {
        // Check if the coach can access the athlete
        this.userService.getAthlete(athleteId, coachId);

        return this.getOwn(athleteId);
    }

    @Transactional
    public CompletedExerciseResponse replaceOwnSets(
        Long athleteId,
        Long completedRoutineId,
        Long completedExerciseId,
        CompletedSetsRequest request
    )
    {
        CompletedRoutine completedRoutine = this.findOwned(completedRoutineId, athleteId);
        CompletedExercise exercise = this.findExercise(completedRoutine, completedExerciseId);

        exercise.clearCompletedSets();

        List<CompletedExerciseSetRequest> sets = request.completedSets();

        // Set numbers come from the order the athlete sent them, starting at 1, the same as when logging
        for (int i = 0; i < sets.size(); i++)
        {
            exercise.addCompletedSet(sets.get(i).toEntity(i + 1));
        }

        // Flushed so the new sets have ids in the response
        this.completedRoutineRepository.flush();

        return CompletedExerciseResponse.from(exercise);
    }

    // Deleting frees up the day, so an athlete who deletes today's log can log it again
    @Transactional
    public void deleteOwn(
        Long athleteId,
        Long completedRoutineId
    )
    {
        this.completedRoutineRepository.delete(this.findOwned(completedRoutineId, athleteId));
    }

    @Transactional
    public void deleteForCoach(
        Long athleteId,
        Long completedRoutineId,
        Long coachId
    )
    {
        // Check if the coach can access the athlete
        this.userService.getAthlete(athleteId, coachId);

        this.deleteOwn(athleteId, completedRoutineId);
    }

    // Every current member of the group is listed, so the coach can see who didn't train as well as who did
    @Transactional(readOnly = true)
    public List<GroupAttendanceResponse> getGroupAttendance(
        Long groupId,
        LocalDate day,
        Long coachId
    )
    {
        this.athleteGroupRepository.findByIdAndOwnerId(groupId, coachId)
            .orElseThrow(() -> new ModelNotFoundException(AthleteGroup.class, groupId));

        Map<Long, CompletedRoutine> logsByAthleteId = this.completedRoutineRepository
            .findByAthleteAthleteGroupIdAndCompletedOn(groupId, day)
            .stream()
            .collect(Collectors.toMap(log -> log.getAthlete().getId(), Function.identity()));

        return this.userRepository.findByCoachIdAndAthleteGroupId(coachId, groupId)
            .stream()
            .sorted(Comparator.comparing(User::getDisplayName, String.CASE_INSENSITIVE_ORDER))
            .map(athlete -> GroupAttendanceResponse.from(athlete, logsByAthleteId.get(athlete.getId())))
            .toList();
    }

    private CompletedRoutine findOwned(
        Long completedRoutineId,
        Long athleteId
    )
    {
        return this.completedRoutineRepository.findByIdAndAthleteId(completedRoutineId, athleteId)
            .orElseThrow(() -> new ModelNotFoundException(CompletedRoutine.class, completedRoutineId));
    }

    private CompletedExercise findExercise(
        CompletedRoutine completedRoutine,
        Long completedExerciseId
    )
    {
        return completedRoutine.getCompletedExercises()
            .stream()
            .filter(exercise -> exercise.getId().equals(completedExerciseId))
            .findFirst()
            .orElseThrow(() -> new ModelNotFoundException(CompletedExercise.class, completedExerciseId));
    }
}
