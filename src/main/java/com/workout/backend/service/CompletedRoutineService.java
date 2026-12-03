package com.workout.backend.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.workout.backend.dto.routine.CompletedRoutineResponse;
import com.workout.backend.repository.CompletedRoutineRepository;

/**
 * Reading workouts after they've been logged. Logging itself stays in RoutineService because it depends on the schedule, while everything here only needs the log.
 */
@Service
public class CompletedRoutineService
{
    private final CompletedRoutineRepository completedRoutineRepository;

    public CompletedRoutineService(
        CompletedRoutineRepository completedRoutineRepository
    )
    {
        this.completedRoutineRepository = completedRoutineRepository;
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







}
