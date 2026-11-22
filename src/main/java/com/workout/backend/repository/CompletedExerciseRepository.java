package com.workout.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.workout.backend.model.exercises.CompletedExercise;

public interface CompletedExerciseRepository extends JpaRepository<CompletedExercise, Long>
{
    Optional<CompletedExercise> findByIdAndCompletedRoutineAthleteId(long id, long athleteId);

    List<CompletedExercise> findByCompletedRoutineAthleteId(long athleteId);

    @Query("""
    select ce from CompletedExercise ce
    where ce.completedRoutine.athlete.id = :athleteId and ce.name = :name
    order by ce.completedRoutine.completedAt asc
    """)
    List<CompletedExercise> findByOwnerIdAndName(@Param("athleteId") long athleteId, @Param("name") String name);
}