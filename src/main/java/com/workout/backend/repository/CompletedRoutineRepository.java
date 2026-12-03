package com.workout.backend.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.workout.backend.model.routines.CompletedRoutine;

public interface CompletedRoutineRepository extends JpaRepository<CompletedRoutine, Long>
{
    boolean existsByAthleteIdAndCompletedOn(long athleteId, LocalDate completedOn);

    // Scoped by athlete so one athlete can't reach another's log by guessing ids
    Optional<CompletedRoutine> findByIdAndAthleteId(long id, long athleteId);

    List<CompletedRoutine> findByAthleteIdOrderByCompletedOnDesc(long athleteId);

    List<CompletedRoutine> findByAthleteAthleteGroupIdAndCompletedOn(long athleteGroupId, LocalDate completedOn);
}
