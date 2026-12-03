package com.workout.backend.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.workout.backend.model.routines.CompletedRoutine;

public interface CompletedRoutineRepository extends JpaRepository<CompletedRoutine, Long>
{
    boolean existsByAthleteIdAndCompletedOn(long athleteId, LocalDate completedOn);

    List<CompletedRoutine> findByAthleteIdOrderByCompletedOnDesc(long athleteId);

    List<CompletedRoutine> findByAthleteAthleteGroupIdAndCompletedOn(long athleteGroupId, LocalDate completedOn);
}
